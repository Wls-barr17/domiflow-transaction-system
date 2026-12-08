package co.domiflow.api.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Issues and verifies HS256 access tokens bound to this API (issuer) and the web client (audience). */
@Service
public class JwtService {
  public static final String ISSUER = "domiflow-api";
  public static final String AUDIENCE = "domiflow-web";
  private static final long CLOCK_SKEW_SECONDS = 30;

  private final SecretKey key;
  private final long expiryHours;

  public JwtService(@Value("${domiflow.jwt.secret}") String secret,
                    @Value("${domiflow.jwt.expiration-hours:8}") long expiryHours) {
    if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
      throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
    }
    if (secret.contains("REPLACE_WITH")) {
      throw new IllegalArgumentException("JWT_SECRET still has the .env.example placeholder; generate a random secret");
    }
    if (expiryHours < 1 || expiryHours > 24 * 7) {
      throw new IllegalArgumentException("JWT_EXPIRATION_HOURS must be between 1 and 168");
    }
    this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    this.expiryHours = expiryHours;
  }

  public String issue(UUID userId, String role) {
    Instant now = Instant.now();
    return Jwts.builder()
      .id(UUID.randomUUID().toString())
      .issuer(ISSUER)
      .audience().add(AUDIENCE).and()
      .subject(userId.toString())
      .claim("role", role)
      .issuedAt(Date.from(now))
      .notBefore(Date.from(now))
      .expiration(Date.from(now.plusSeconds(expiryHours * 3600)))
      .signWith(key, Jwts.SIG.HS256)
      .compact();
  }

  /** @throws JwtException when the token is invalid, expired or not meant for this API. */
  public UserPrincipal parse(String token) {
    Claims claims = Jwts.parser()
      .verifyWith(key)
      .requireIssuer(ISSUER)
      .requireAudience(AUDIENCE)
      .clockSkewSeconds(CLOCK_SKEW_SECONDS)
      .build()
      .parseSignedClaims(token)
      .getPayload();
    try {
      return new UserPrincipal(UUID.fromString(claims.getSubject()), claims.get("role", String.class));
    } catch (IllegalArgumentException | NullPointerException e) {
      throw new io.jsonwebtoken.MalformedJwtException("Invalid subject", e);
    }
  }
}
