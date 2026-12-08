package co.domiflow.api.error;

import org.springframework.http.HttpStatus;

/** Raised when a client exceeds a rate limit; carries the Retry-After value in seconds. */
public class RateLimitException extends ApiException {
  private final long retryAfterSeconds;

  public RateLimitException(String message, long retryAfterSeconds) {
    super(HttpStatus.TOO_MANY_REQUESTS, message);
    this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
  }

  public long retryAfterSeconds() { return retryAfterSeconds; }
}
