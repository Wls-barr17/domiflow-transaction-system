package co.domiflow.api.controller;

import co.domiflow.api.common.JsonMaps;
import co.domiflow.api.dto.MerchantRequests;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.MerchantPortalService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/my")
public class MerchantPortalController {
  private final MerchantPortalService portal;

  public MerchantPortalController(MerchantPortalService portal) {
    this.portal = portal;
  }

  @GetMapping("/merchant")
  public Map<String, Object> merchant(@AuthenticationPrincipal UserPrincipal user) {
    return portal.merchant(user);
  }

  @PatchMapping("/merchant")
  public Map<String, Object> setOpen(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody MerchantRequests.Availability body) {
    return portal.setOpen(user, body.open());
  }

  @GetMapping("/products")
  public List<Map<String, Object>> products(@AuthenticationPrincipal UserPrincipal user) {
    return portal.products(user);
  }

  @PostMapping("/products")
  public Map<String, Object> createProduct(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody MerchantRequests.Product body) {
    return portal.createProduct(user, body);
  }

  @PutMapping("/products/{id}")
  public Map<String, Object> updateProduct(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                           @Valid @RequestBody MerchantRequests.Product body) {
    return portal.updateProduct(user, id, body);
  }

  @DeleteMapping("/products/{id}")
  public Map<String, Object> deleteProduct(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    portal.deactivateProduct(user, id);
    return JsonMaps.ok();
  }

  @PatchMapping("/products/{id}/stock")
  public Map<String, Object> setStock(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                      @Valid @RequestBody MerchantRequests.Stock body) {
    return portal.setStock(user, id, body.stock());
  }

  @PostMapping("/categories")
  public Map<String, Object> addCategory(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody MerchantRequests.Category body) {
    return portal.addCategory(user, body.name());
  }

  @DeleteMapping("/categories/{name}")
  public Map<String, Object> removeCategory(@AuthenticationPrincipal UserPrincipal user, @PathVariable String name) {
    return portal.removeCategory(user, name);
  }
}
