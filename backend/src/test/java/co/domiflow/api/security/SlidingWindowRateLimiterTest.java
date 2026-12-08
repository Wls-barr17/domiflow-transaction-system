package co.domiflow.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import co.domiflow.api.error.RateLimitException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class SlidingWindowRateLimiterTest {
  /** Mutable clock for deterministic window tests. */
  static final class TestClock extends Clock {
    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    void advance(Duration d) { now = now.plus(d); }
    @Override public Instant instant() { return now; }
    @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(java.time.ZoneId zone) { return this; }
  }

  @Test
  void blocksAfterLimitAndReportsRetryAfter() {
    TestClock clock = new TestClock();
    SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(3, Duration.ofMinutes(1), clock);
    assertThat(limiter.acquire("k")).isZero();
    assertThat(limiter.acquire("k")).isZero();
    assertThat(limiter.acquire("k")).isZero();
    long wait = limiter.acquire("k");
    assertThat(wait).isBetween(1L, 61L);
    assertThat(limiter.acquire("other")).isZero();
  }

  @Test
  void windowSlidesAndResetClears() {
    TestClock clock = new TestClock();
    SlidingWindowRateLimiter limiter = new SlidingWindowRateLimiter(2, Duration.ofMinutes(1), clock);
    limiter.record("k");
    clock.advance(Duration.ofSeconds(30));
    limiter.record("k");
    assertThat(limiter.retryAfterSeconds("k")).isPositive();
    clock.advance(Duration.ofSeconds(31));
    assertThat(limiter.retryAfterSeconds("k")).isZero();
    limiter.record("k");
    assertThat(limiter.retryAfterSeconds("k")).isPositive();
    limiter.reset("k");
    assertThat(limiter.retryAfterSeconds("k")).isZero();
  }

  @Test
  void loginProtectionLocksAccountAfterTenFailuresAndUnlocksOnSuccess() {
    TestClock clock = new TestClock();
    AbuseProtection abuse = new AbuseProtection(clock);
    for (int i = 0; i < 10; i++) {
      abuse.checkLogin("1.1.1.1", "a@b.co");
      abuse.loginFailed("1.1.1.1", "a@b.co");
    }
    assertThatThrownBy(() -> abuse.checkLogin("1.1.1.1", "a@b.co"))
      .isInstanceOf(RateLimitException.class)
      .satisfies(e -> assertThat(((RateLimitException) e).retryAfterSeconds()).isPositive());
    abuse.checkLogin("2.2.2.2", "a@b.co");
    abuse.loginSucceeded("1.1.1.1", "a@b.co");
    abuse.checkLogin("1.1.1.1", "a@b.co");
    clock.advance(Duration.ofMinutes(16));
    abuse.checkLogin("1.1.1.1", "a@b.co");
  }

  @Test
  void registrationLimitedPerIp() {
    AbuseProtection abuse = new AbuseProtection(new TestClock());
    for (int i = 0; i < 5; i++) abuse.checkRegistration("9.9.9.9");
    assertThatThrownBy(() -> abuse.checkRegistration("9.9.9.9")).isInstanceOf(RateLimitException.class);
  }
}
