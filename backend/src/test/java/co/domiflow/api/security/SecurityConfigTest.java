package co.domiflow.api.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import co.domiflow.api.controller.AdminController;
import co.domiflow.api.controller.AuthController;
import co.domiflow.api.controller.CatalogController;
import co.domiflow.api.service.AdminService;
import co.domiflow.api.service.AuthService;
import co.domiflow.api.service.CatalogService;
import co.domiflow.api.service.DeliveryService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = { CatalogController.class, AdminController.class, AuthController.class })
@Import({ SecurityConfig.class, JwtService.class, JsonSecurityHandlers.class, AbuseProtection.class })
@TestPropertySource(properties = {
  "domiflow.jwt.secret=test-secret-with-more-than-thirty-two-bytes-0123456789",
  "domiflow.cors.allowed-origin=http://localhost:5173"
})
class SecurityConfigTest {
  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;
  @MockBean CatalogService catalog;
  @MockBean AdminService admin;
  @MockBean DeliveryService deliveries;
  @MockBean AuthService auth;
  @MockBean ActiveUserLookup users;

  @Test
  void catalogIsPublicAndHasSecurityHeaders() throws Exception {
    when(catalog.merchants(any())).thenReturn(List.of(Map.of("name", "Demo")));
    mvc.perform(get("/api/merchants"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$[0].name").value("Demo"))
      .andExpect(header().string("X-Content-Type-Options", "nosniff"))
      .andExpect(header().string("X-Frame-Options", "DENY"))
      .andExpect(header().string("Referrer-Policy", "no-referrer"))
      .andExpect(header().exists("Content-Security-Policy"));
  }

  @Test
  void writesToPublicPathsRequireAuthentication() throws Exception {
    mvc.perform(post("/api/merchants").contentType(MediaType.APPLICATION_JSON).content("{}"))
      .andExpect(status().isUnauthorized())
      .andExpect(jsonPath("$.message").exists());
  }

  @Test
  void adminEndpointsRejectAnonymousAndOtherRoles() throws Exception {
    mvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());

    UUID id = UUID.randomUUID();
    when(users.activeRole(id)).thenReturn(Optional.of("CLIENTE"));
    mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + jwt.issue(id, "CLIENTE")))
      .andExpect(status().isForbidden())
      .andExpect(jsonPath("$.message").value("No tienes permisos para esta acción"));
  }

  @Test
  void roleIsReloadedFromDatabaseNotTrustedFromToken() throws Exception {
    UUID id = UUID.randomUUID();
    when(users.activeRole(id)).thenReturn(Optional.of("CLIENTE"));
    mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + jwt.issue(id, "ADMINISTRADOR")))
      .andExpect(status().isForbidden());
  }

  @Test
  void deactivatedUserIsAnonymous() throws Exception {
    UUID id = UUID.randomUUID();
    when(users.activeRole(id)).thenReturn(Optional.empty());
    mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + jwt.issue(id, "ADMINISTRADOR")))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void adminCanReachAdminEndpoints() throws Exception {
    UUID id = UUID.randomUUID();
    when(users.activeRole(id)).thenReturn(Optional.of("ADMINISTRADOR"));
    when(admin.users(any())).thenReturn(List.of());
    mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + jwt.issue(id, "ADMINISTRADOR")))
      .andExpect(status().isOk());
  }

  @Test
  void registerRejectsWeakPasswordWithFieldErrors() throws Exception {
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
        .content("{\"name\":\"Ana Pérez\",\"email\":\"ana@example.com\",\"password\":\"onlyletters\"}"))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.errors[0].field").value("password"));
  }

  @Test
  void invalidUuidReturns400() throws Exception {
    mvc.perform(get("/api/merchants/not-a-uuid")).andExpect(status().isBadRequest());
  }
}
