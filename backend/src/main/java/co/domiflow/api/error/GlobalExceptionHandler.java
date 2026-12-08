package co.domiflow.api.error;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Single place that turns exceptions into {"message": ...} JSON bodies without leaking internals. */
@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(RateLimitException.class)
  public ResponseEntity<Map<String, Object>> rateLimited(RateLimitException e) {
    return ResponseEntity.status(e.status())
      .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.retryAfterSeconds()))
      .body(body(e.getMessage()));
  }

  @ExceptionHandler(ApiException.class)
  public ResponseEntity<Map<String, Object>> api(ApiException e) {
    Map<String, Object> body = new LinkedHashMap<>(e.details());
    body.put("message", e.getMessage());
    return ResponseEntity.status(e.status()).body(body);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e) {
    List<Map<String, Object>> errors = e.getBindingResult().getFieldErrors().stream()
      .map(error -> Map.<String, Object>of("field", error.getField(),
        "message", error.getDefaultMessage() == null ? "Valor no válido" : error.getDefaultMessage()))
      .toList();
    String message = errors.isEmpty() ? "Revisa los campos obligatorios" : errors.get(0).get("message").toString();
    Map<String, Object> body = body(message);
    body.put("errors", errors);
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(HandlerMethodValidationException.class)
  public ResponseEntity<Map<String, Object>> invalidParameters(HandlerMethodValidationException e) {
    return ResponseEntity.badRequest().body(body("Revisa los parámetros de la solicitud"));
  }

  @ExceptionHandler({ MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
    NumberFormatException.class, IllegalArgumentException.class })
  public ResponseEntity<Map<String, Object>> badParameter(Exception e) {
    return ResponseEntity.badRequest().body(body("Uno de los valores enviados no es válido"));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<Map<String, Object>> malformed(HttpMessageNotReadableException e) {
    return ResponseEntity.badRequest().body(body("El cuerpo de la solicitud no tiene un formato válido"));
  }

  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> method(HttpRequestMethodNotSupportedException e) {
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(body("Método HTTP no permitido"));
  }

  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<Map<String, Object>> mediaType(HttpMediaTypeNotSupportedException e) {
    return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(body("Envía la solicitud como JSON"));
  }

  @ExceptionHandler({ NoResourceFoundException.class, EmptyResultDataAccessException.class })
  public ResponseEntity<Map<String, Object>> missing(Exception e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body("No se encontró el registro solicitado"));
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<Map<String, Object>> denied(AccessDeniedException e) {
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body("No tienes permisos para esta acción"));
  }

  @ExceptionHandler(DuplicateKeyException.class)
  public ResponseEntity<Map<String, Object>> duplicate(DuplicateKeyException e) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(body("El correo o registro ya existe"));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<Map<String, Object>> constraint(DataIntegrityViolationException e) {
    log.debug("Data integrity violation", e);
    return ResponseEntity.status(HttpStatus.CONFLICT).body(body("La operación entra en conflicto con datos existentes"));
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<Map<String, Object>> status(ResponseStatusException e) {
    String reason = e.getReason() == null ? "No se pudo completar la solicitud" : e.getReason();
    return ResponseEntity.status(e.getStatusCode()).body(body(reason));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<Map<String, Object>> unexpected(Exception e) {
    log.error("Unhandled error", e);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
      .body(body("Ocurrió un error inesperado. Intenta de nuevo en unos minutos."));
  }

  private static Map<String, Object> body(String message) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("message", message);
    return body;
  }
}
