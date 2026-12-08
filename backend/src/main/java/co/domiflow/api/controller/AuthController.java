package co.domiflow.api.controller;

import co.domiflow.api.security.AbuseProtection;
import co.domiflow.api.security.StrongPassword;
import co.domiflow.api.security.UserPrincipal;
import co.domiflow.api.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {
  private final AuthService auth;
  private final AbuseProtection abuse;

  public AuthController(AuthService auth, AbuseProtection abuse) {
    this.auth = auth;
    this.abuse = abuse;
  }

  public record RegisterRequest(
    @NotBlank(message = "Escribe tu nombre completo") @Size(min = 3, max = 120, message = "El nombre debe tener entre 3 y 120 caracteres") String name,
    @NotBlank(message = "Escribe tu correo") @Email(message = "Correo no válido") @Size(max = 254, message = "Correo no válido") String email,
    @NotBlank(message = "Escribe una contraseña") @StrongPassword String password,
    @Size(max = 30, message = "El teléfono es demasiado largo") String phone) {}

  public record LoginRequest(
    @NotBlank(message = "Escribe tu correo") @Email(message = "Correo no válido") @Size(max = 254, message = "Correo no válido") String email,
    @NotBlank(message = "Escribe tu contraseña") @Size(max = 128, message = "Correo o contraseña incorrectos") String password) {}

  public record ProfileRequest(
    @NotBlank(message = "Escribe tu nombre completo") @Size(min = 3, max = 120, message = "El nombre debe tener entre 3 y 120 caracteres") String name,
    @Size(max = 30, message = "El teléfono es demasiado largo") String phone,
    @Size(max = 2048, message = "La foto debe usar una URL HTTPS válida") String avatarUrl) {}

  @PostMapping("/auth/register")
  public Map<String, Object> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
    abuse.checkRegistration(http.getRemoteAddr());
    return auth.register(request.name(), request.email(), request.password(), request.phone());
  }

  @PostMapping("/auth/login")
  public Map<String, Object> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
    return auth.login(request.email(), request.password(), http.getRemoteAddr());
  }

  @GetMapping("/auth/me")
  public Map<String, Object> me(@AuthenticationPrincipal UserPrincipal user) {
    return auth.currentUser(user.id());
  }

  @PutMapping("/profile")
  public Map<String, Object> updateProfile(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody ProfileRequest request) {
    return auth.updateProfile(user.id(), request.name(), request.phone(), request.avatarUrl());
  }
}
