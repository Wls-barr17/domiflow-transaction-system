package co.domiflow.api.error;

import java.util.Map;
import org.springframework.http.HttpStatus;

/** Business error translated to a JSON response by {@link GlobalExceptionHandler}. */
public class ApiException extends RuntimeException {
  private final HttpStatus status;
  private final Map<String, Object> details;

  public ApiException(HttpStatus status, String message) {
    this(status, message, Map.of());
  }

  public ApiException(HttpStatus status, String message, Map<String, Object> details) {
    super(message);
    this.status = status;
    this.details = details;
  }

  public HttpStatus status() { return status; }
  public Map<String, Object> details() { return details; }

  public static ApiException forbidden() {
    return new ApiException(HttpStatus.FORBIDDEN, "No tienes permisos para esta acción");
  }
}
