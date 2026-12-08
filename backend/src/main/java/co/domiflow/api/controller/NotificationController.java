package co.domiflow.api.controller;

import co.domiflow.api.common.JsonMaps;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.NotificationService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
  private final NotificationService notifications;

  public NotificationController(NotificationService notifications) {
    this.notifications = notifications;
  }

  @GetMapping
  public List<Map<String, Object>> list(@AuthenticationPrincipal UserPrincipal user) {
    return notifications.latest(user.id());
  }

  @PatchMapping("/read-all")
  public Map<String, Object> readAll(@AuthenticationPrincipal UserPrincipal user) {
    notifications.markAllRead(user.id());
    return JsonMaps.ok();
  }

  @PatchMapping("/{id}/read")
  public Map<String, Object> read(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    notifications.markRead(user.id(), id);
    return JsonMaps.ok();
  }
}
