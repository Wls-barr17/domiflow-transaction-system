package co.domiflow.api.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** In-app notifications. Every write path in the API goes through {@link #notify}. */
@Service
public class NotificationService {
  private final JdbcTemplate db;

  public NotificationService(JdbcTemplate db) {
    this.db = db;
  }

  public void notify(UUID userId, String text) {
    if (userId == null) return;
    db.update("insert into notifications(user_id,text) values(?,?)", userId, text);
  }

  public List<Map<String, Object>> latest(UUID userId) {
    return db.queryForList("""
      select id, user_id as "userId", text, read, created_at as "createdAt"
      from notifications where user_id=? order by created_at desc limit 50""", userId);
  }

  public void markAllRead(UUID userId) {
    db.update("update notifications set read=true where user_id=? and read=false", userId);
  }

  public void markRead(UUID userId, UUID notificationId) {
    db.update("update notifications set read=true where id=? and user_id=?", notificationId, userId);
  }
}
