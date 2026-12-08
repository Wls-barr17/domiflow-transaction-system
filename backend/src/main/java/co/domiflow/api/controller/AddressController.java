package co.domiflow.api.controller;

import co.domiflow.api.common.JsonMaps;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.AddressService;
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
@RequestMapping("/api/addresses")
public class AddressController {
  private final AddressService addresses;

  public AddressController(AddressService addresses) {
    this.addresses = addresses;
  }

  @GetMapping
  public List<Map<String, Object>> list(@AuthenticationPrincipal UserPrincipal user) {
    return addresses.list(user.id());
  }

  @PostMapping
  public Map<String, Object> create(@AuthenticationPrincipal UserPrincipal user, @RequestBody Map<String, Object> input) {
    return addresses.create(user.id(), input);
  }

  @PutMapping("/{id}")
  public Map<String, Object> update(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id, @RequestBody Map<String, Object> input) {
    return addresses.update(user.id(), id, input);
  }

  @PatchMapping("/{id}/default")
  public Map<String, Object> makeDefault(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    addresses.makeDefault(user.id(), id);
    return JsonMaps.ok();
  }

  @DeleteMapping("/{id}")
  public Map<String, Object> delete(@AuthenticationPrincipal UserPrincipal user, @PathVariable UUID id) {
    addresses.delete(user.id(), id);
    return JsonMaps.ok();
  }
}
