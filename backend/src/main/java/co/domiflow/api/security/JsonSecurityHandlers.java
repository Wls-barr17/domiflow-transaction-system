package co.domiflow.api.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** JSON bodies for 401/403 responses produced by the security filter chain. */
@Component
public class JsonSecurityHandlers {
  private final ObjectMapper json;

  public JsonSecurityHandlers(ObjectMapper json) {
    this.json = json;
  }

  public AuthenticationEntryPoint unauthorized() {
    return (request, response, e) -> write(response, HttpServletResponse.SC_UNAUTHORIZED, "Inicia sesión para continuar");
  }

  public AccessDeniedHandler forbidden() {
    return (request, response, e) -> write(response, HttpServletResponse.SC_FORBIDDEN, "No tienes permisos para esta acción");
  }

  private void write(HttpServletResponse response, int status, String message) throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    json.writeValue(response.getOutputStream(), Map.of("message", message));
  }
}
