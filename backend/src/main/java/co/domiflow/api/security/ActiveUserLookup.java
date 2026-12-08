package co.domiflow.api.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Reloads the current role on every request so deactivations and role changes apply immediately. */
@Component
public class ActiveUserLookup {
  private final JdbcTemplate db;

  public ActiveUserLookup(JdbcTemplate db) {
    this.db = db;
  }

  public Optional<String> activeRole(UUID userId) {
    return db.query("select role from app_users where id=? and active=true",
      (rs, row) -> rs.getString("role"), userId).stream().findFirst();
  }
}
