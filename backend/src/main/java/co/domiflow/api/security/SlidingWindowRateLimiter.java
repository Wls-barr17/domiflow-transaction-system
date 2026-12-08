package co.domiflow.api.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window counter. Good enough for a single API instance; use a shared
 * store (Redis, Bucket4j, gateway limits) when running several replicas.
 */
public class SlidingWindowRateLimiter {
  private static final int CLEANUP_THRESHOLD = 10_000;

  private final int limit;
  private final Duration window;
  private final Clock clock;
  private final Map<String, Deque<Instant>> events = new ConcurrentHashMap<>();

  public SlidingWindowRateLimiter(int limit, Duration window, Clock clock) {
    if (limit < 1) throw new IllegalArgumentException("limit must be positive");
    this.limit = limit;
    this.window = window;
    this.clock = clock;
  }

  /** @return 0 when another event is allowed now, otherwise the seconds to wait. */
  public long retryAfterSeconds(String key) {
    Deque<Instant> deque = events.get(key);
    if (deque == null) return 0;
    synchronized (deque) {
      Instant now = clock.instant();
      prune(deque, now);
      if (deque.size() < limit) return 0;
      Instant oldest = deque.peekFirst();
      long seconds = Duration.between(now, oldest.plus(window)).toSeconds();
      return Math.max(1, seconds + 1);
    }
  }

  public void record(String key) {
    maybeCleanup();
    Deque<Instant> deque = events.computeIfAbsent(key, k -> new ArrayDeque<>());
    synchronized (deque) {
      Instant now = clock.instant();
      prune(deque, now);
      deque.addLast(now);
      while (deque.size() > limit) deque.pollFirst();
    }
  }

  /** Checks and records in one step. @return 0 if allowed, otherwise seconds to wait. */
  public long acquire(String key) {
    long wait = retryAfterSeconds(key);
    if (wait == 0) record(key);
    return wait;
  }

  public void reset(String key) {
    events.remove(key);
  }

  int trackedKeys() { return events.size(); }

  private void prune(Deque<Instant> deque, Instant now) {
    Instant cutoff = now.minus(window);
    while (!deque.isEmpty() && !deque.peekFirst().isAfter(cutoff)) deque.pollFirst();
  }

  private void maybeCleanup() {
    if (events.size() < CLEANUP_THRESHOLD) return;
    Instant now = clock.instant();
    events.entrySet().removeIf(entry -> {
      synchronized (entry.getValue()) {
        prune(entry.getValue(), now);
        return entry.getValue().isEmpty();
      }
    });
  }
}
