package co.domiflow.api.service;

import co.domiflow.api.common.Inputs;
import co.domiflow.api.common.Roles;
import co.domiflow.api.error.ApiException;
import co.domiflow.api.security.AbuseProtection;
import co.domiflow.api.security.JwtService;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
  private static final String INVALID_CREDENTIALS = "Correo o contraseña incorrectos";

  private final JdbcTemplate db;
  private final PasswordEncoder passwords;
  private final JwtService jwt;
  private final AbuseProtection abuse;
  /** Compared against when the account does not exist, so response time does not reveal registered emails. */
  private final String dummyHash;

  public AuthService(JdbcTemplate db, PasswordEncoder passwords, JwtService jwt, AbuseProtection abuse) {
    this.db = db;
    this.passwords = passwords;
    this.jwt = jwt;
    this.abuse = abuse;
    this.dummyHash = passwords.encode(UUID.randomUUID().toString());
  }

  @Transactional
  public Map<String, Object> register(String name, String email, String password, String phone) {
    String normalizedEmail = Inputs.email(email);
    Integer matches = db.queryForObject("select count(*) from app_users where lower(email)=?", Integer.class, normalizedEmail);
    if (matches != null && matches > 0) throw new ApiException(HttpStatus.CONFLICT, "Ese correo ya está registrado");

    UUID userId = UUID.randomUUID();
    db.update("insert into app_users(id,name,email,phone,password_hash,role) values(?,?,?,?,?,?)",
      userId, name.trim(), normalizedEmail, Inputs.text(phone), passwords.encode(password), Roles.CLIENTE);
    return session(userId, Roles.CLIENTE);
  }

  public Map<String, Object> login(String email, String password, String clientIp) {
    String normalizedEmail = Inputs.email(email);
    abuse.checkLogin(clientIp, normalizedEmail);
    var matches = db.query("select id,password_hash,role,active from app_users where lower(email)=?",
      (rs, row) -> new Account(rs.getObject("id", UUID.class), rs.getString("password_hash"), rs.getString("role"), rs.getBoolean("active")),
      normalizedEmail);
    Account account = matches.isEmpty() ? null : matches.get(0);
    boolean passwordOk = passwords.matches(password, account == null ? dummyHash : account.passwordHash());
    if (account == null || !passwordOk || !account.active()) {
      abuse.loginFailed(clientIp, normalizedEmail);
      throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
    }
    abuse.loginSucceeded(clientIp, normalizedEmail);
    return session(account.id(), account.role());
  }

  public Map<String, Object> currentUser(UUID userId) {
    return db.queryForMap("""
      select id, name, email, phone, avatar_url as "avatarUrl", role, available, active, created_at as "createdAt"
      from app_users where id=? and active=true""", userId);
  }

  public Map<String, Object> updateProfile(UUID userId, String name, String phone, String avatarUrl) {
    if (name == null || name.trim().length() < 3) throw new ApiException(HttpStatus.BAD_REQUEST, "Escribe tu nombre completo");
    String image = Inputs.httpsImageUrl(avatarUrl);
    db.update("update app_users set name=?,phone=?,avatar_url=? where id=? and active=true",
      name.trim(), Inputs.text(phone), image, userId);
    return currentUser(userId);
  }

  private Map<String, Object> session(UUID userId, String role) {
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("token", jwt.issue(userId, role));
    response.put("user", currentUser(userId));
    return response;
  }

  private record Account(UUID id, String passwordHash, String role, boolean active) {}
}
