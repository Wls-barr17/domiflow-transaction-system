package co.domiflow.api.controller;

import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.WompiPaymentService;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class WompiPaymentController {
  private final WompiPaymentService payments;

  public WompiPaymentController(WompiPaymentService payments) {
    this.payments = payments;
  }

  @GetMapping("/payments/provider")
  public Map<String, Object> provider() {
    return payments.providerStatus();
  }

  @PostMapping("/orders/{orderId}/payments/wompi/session")
  public Map<String, Object> createSession(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID orderId) {
    return payments.createCheckout(user, orderId);
  }

  /** Public endpoint: authenticity is proven by the event checksum, not by a bearer token. */
  @PostMapping("/webhooks/wompi")
  public Map<String, Object> receiveEvent(@RequestBody Map<String, Object> event) {
    return payments.receiveEvent(event);
  }
}
