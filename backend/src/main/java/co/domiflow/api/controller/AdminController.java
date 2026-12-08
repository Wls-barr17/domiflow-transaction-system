package co.domiflow.api.controller;

import co.domiflow.api.common.JsonMaps;
import co.domiflow.api.dto.AdminRequests;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.AdminService;
import co.domiflow.api.service.DeliveryService;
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

/** CRM endpoints. URL access is restricted to ADMINISTRADOR in SecurityConfig and re-checked in the services. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
  private final AdminService admin;
  private final DeliveryService deliveries;

  public AdminController(AdminService admin, DeliveryService deliveries) {
    this.admin = admin;
    this.deliveries = deliveries;
  }

  @GetMapping("/stats")
  public Map<String, Object> stats(@AuthenticationPrincipal UserPrincipal user) {
    return admin.stats(user);
  }

  @GetMapping("/payments")
  public List<Map<String, Object>> payments(@AuthenticationPrincipal UserPrincipal user) {
    return admin.payments(user);
  }

  @GetMapping("/users")
  public List<Map<String, Object>> users(@AuthenticationPrincipal UserPrincipal user) {
    return admin.users(user);
  }

  @PostMapping("/users")
  public Map<String, Object> createUser(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody AdminRequests.CreateUser body) {
    return admin.createUser(user, body);
  }

  @PatchMapping("/users/{id}/role")
  public Map<String, Object> changeRole(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                        @Valid @RequestBody AdminRequests.ChangeRole body) {
    return admin.changeRole(user, id, body.role());
  }

  @PatchMapping("/users/{id}/active")
  public Map<String, Object> setUserActive(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                           @Valid @RequestBody AdminRequests.SetActive body) {
    return admin.setUserActive(user, id, body.active());
  }

  @GetMapping("/employees")
  public List<Map<String, Object>> employees(@AuthenticationPrincipal UserPrincipal user) {
    return admin.employees(user);
  }

  @PostMapping("/employees")
  public Map<String, Object> createEmployee(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody AdminRequests.Employee body) {
    return admin.createEmployee(user, body);
  }

  @PutMapping("/employees/{id}")
  public Map<String, Object> updateEmployee(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                            @Valid @RequestBody AdminRequests.Employee body) {
    return admin.updateEmployee(user, id, body);
  }

  @PatchMapping("/employees/{id}/active")
  public Map<String, Object> setEmployeeActive(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                               @Valid @RequestBody AdminRequests.SetActive body) {
    return admin.setEmployeeActive(user, id, body.active());
  }

  @DeleteMapping("/employees/{id}")
  public Map<String, Object> deleteEmployee(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    admin.deleteEmployee(user, id);
    return JsonMaps.ok();
  }

  @GetMapping("/merchants")
  public List<Map<String, Object>> merchants(@AuthenticationPrincipal UserPrincipal user) {
    return admin.merchants(user);
  }

  @PostMapping("/merchants")
  public Map<String, Object> createMerchant(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody AdminRequests.CreateMerchant body) {
    return admin.createMerchant(user, body);
  }

  @PatchMapping("/merchants/{id}/active")
  public Map<String, Object> setMerchantActive(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                               @Valid @RequestBody AdminRequests.SetActive body) {
    return admin.setMerchantActive(user, id, body.active());
  }

  @GetMapping("/couriers")
  public List<Map<String, Object>> couriers(@AuthenticationPrincipal UserPrincipal user) {
    return admin.couriers(user);
  }

  @GetMapping("/deliveries")
  public List<Map<String, Object>> deliveries(@AuthenticationPrincipal UserPrincipal user) {
    return deliveries.all(user);
  }

  @PostMapping("/deliveries/{id}/assign")
  public Map<String, Object> assign(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id,
                                    @Valid @RequestBody AdminRequests.AssignDelivery body) {
    return deliveries.assign(user, id, body.courierId());
  }
}
