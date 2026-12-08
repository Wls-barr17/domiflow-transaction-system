package co.domiflow.api.controller;

import co.domiflow.api.dto.OperationRequests;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.DeliveryService;
import jakarta.validation.Valid;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DeliveryController {
  private final DeliveryService deliveries;

  public DeliveryController(DeliveryService deliveries) {
    this.deliveries = deliveries;
  }

  @GetMapping("/deliveries")
  public Map<String, Object> board(@AuthenticationPrincipal UserPrincipal user) {
    return deliveries.courierBoard(user);
  }

  @PatchMapping("/courier/availability")
  public Map<String, Object> availability(@AuthenticationPrincipal UserPrincipal user,
                                          @Valid @RequestBody OperationRequests.CourierAvailability body) {
    return deliveries.setAvailability(user, body.available());
  }

  @PostMapping("/deliveries/{id}/take")
  public Map<String, Object> take(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    return deliveries.take(user, id);
  }

  @PatchMapping("/deliveries/{id}/status")
  public Map<String, Object> updateStatus(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                          @Valid @RequestBody OperationRequests.StatusChange body) {
    return deliveries.updateStatus(user, id, body.status());
  }
}
