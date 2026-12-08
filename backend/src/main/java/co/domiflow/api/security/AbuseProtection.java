package co.domiflow.api.security;

import co.domiflow.api.error.RateLimitException;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Brute-force and abuse limits for public or sensitive endpoints.
 * Client IPs come from {@code request.getRemoteAddr()}, which only reflects X-Forwarded-For
 * when {@code server.forward-headers-strategy} is enabled behind a trusted proxy.
 */
@Component
public class AbuseProtection {
  private final SlidingWindowRateLimiter loginFailuresByAccount;
  private final SlidingWindowRateLimiter loginFailuresByIp;
  private final SlidingWindowRateLimiter registrationsByIp;
  private final SlidingWindowRateLimiter couponChecks;

  public AbuseProtection() {
    this(Clock.systemUTC());
  }

  public AbuseProtection(Clock clock) {
    this.loginFailuresByAccount = new SlidingWindowRateLimiter(10, Duration.ofMinutes(15), clock);
    this.loginFailuresByIp = new SlidingWindowRateLimiter(50, Duration.ofMinutes(15), clock);
    this.registrationsByIp = new SlidingWindowRateLimiter(5, Duration.ofHours(1), clock);
    this.couponChecks = new SlidingWindowRateLimiter(30, Duration.ofMinutes(1), clock);
  }

  public void checkLogin(String ip, String email) {
    long wait = Math.max(loginFailuresByAccount.retryAfterSeconds(accountKey(ip, email)), loginFailuresByIp.retryAfterSeconds(ip));
    if (wait > 0) throw new RateLimitException("Demasiados intentos fallidos. Espera unos minutos antes de volver a intentar.", wait);
  }

  public void loginFailed(String ip, String email) {
    loginFailuresByAccount.record(accountKey(ip, email));
    loginFailuresByIp.record(ip);
  }

  public void loginSucceeded(String ip, String email) {
    loginFailuresByAccount.reset(accountKey(ip, email));
  }

  public void checkRegistration(String ip) {
    long wait = registrationsByIp.acquire(ip);
    if (wait > 0) throw new RateLimitException("Se crearon demasiadas cuentas desde esta red. Intenta más tarde.", wait);
  }

  public void checkCoupon(String key) {
    long wait = couponChecks.acquire(key);
    if (wait > 0) throw new RateLimitException("Validaste demasiados cupones seguidos. Espera un momento.", wait);
  }

  private static String accountKey(String ip, String email) {
    return email + "|" + ip;
  }
}
