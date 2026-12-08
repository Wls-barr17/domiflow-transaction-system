package co.domiflow.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
  private static final String SECRET = "test-secret-with-more-than-thirty-two-bytes-0123456789";
  private final JwtService jwt = new JwtService(SECRET, 8);

  @Test
  void issuesAndParsesToken() {
    UUID id = UUID.randomUUID();
    UserPrincipal user = jwt.parse(jwt.issue(id, "CLIENTE"));
    assertThat(user.id()).isEqualTo(id);
    assertThat(user.role()).isEqualTo("CLIENTE");
  }

  @Test
  void rejectsShortOrPlaceholderSecrets() {
    assertThatThrownBy(() -> new JwtService("too-short", 8)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new JwtService("REPLACE_WITH_A_RANDOM_SECRET_OF_AT_LEAST_32_BYTES", 8))
      .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsTokenSignedWithAnotherKey() {
    String foreign = new JwtService("another-secret-with-more-than-thirty-two-bytes-xyz", 8).issue(UUID.randomUUID(), "ADMINISTRADOR");
    assertThatThrownBy(() -> jwt.parse(foreign)).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsWrongIssuerOrAudience() {
    assertThatThrownBy(() -> jwt.parse(token("someone-else", JwtService.AUDIENCE))).isInstanceOf(JwtException.class);
    assertThatThrownBy(() -> jwt.parse(token(JwtService.ISSUER, "another-app"))).isInstanceOf(JwtException.class);
    assertThatThrownBy(() -> jwt.parse(token(null, null))).isInstanceOf(JwtException.class);
  }

  @Test
  void rejectsExpiredToken() {
    Instant past = Instant.now().minusSeconds(3600);
    String expired = Jwts.builder().issuer(JwtService.ISSUER).audience().add(JwtService.AUDIENCE).and()
      .subject(UUID.randomUUID().toString()).claim("role", "CLIENTE")
      .issuedAt(Date.from(past.minusSeconds(60))).expiration(Date.from(past))
      .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    assertThatThrownBy(() -> jwt.parse(expired)).isInstanceOf(JwtException.class);
  }

  private static String token(String issuer, String audience) {
    var builder = Jwts.builder().subject(UUID.randomUUID().toString()).claim("role", "ADMINISTRADOR")
      .expiration(Date.from(Instant.now().plusSeconds(600)));
    if (issuer != null) builder.issuer(issuer);
    if (audience != null) builder.audience().add(audience);
    return builder.signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
  }
}
