package co.domiflow.api.controller;

import co.domiflow.api.dto.OperationRequests;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
  private final OrderService orders;

  public OrderController(OrderService orders) {
    this.orders = orders;
  }

  @PostMapping
  public Map<String, Object> create(@AuthenticationPrincipal UserPrincipal user, @RequestBody Map<String, Object> body) {
    return orders.create(user, body);
  }

  @GetMapping
  public List<Map<String, Object>> list(@AuthenticationPrincipal UserPrincipal user, @RequestParam(required = false) String status) {
    return orders.list(user, status);
  }

  @GetMapping("/{id}")
  public Map<String, Object> get(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    return orders.get(user, id);
  }

  @PatchMapping("/{id}/status")
  public Map<String, Object> updateStatus(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                          @Valid @RequestBody OperationRequests.StatusChange body) {
    return orders.changeStatus(user, id, body.status());
  }

  @PostMapping("/{id}/rating")
  public Map<String, Object> rate(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                  @Valid @RequestBody OperationRequests.Rating body) {
    return orders.rate(user, id, body.merchant(), body.courier(), body.comment());
  }
}
