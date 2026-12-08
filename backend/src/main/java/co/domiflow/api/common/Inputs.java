package co.domiflow.api.common;

import co.domiflow.api.error.ApiException;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;

/** Normalization and validation helpers shared by services. */
public final class Inputs {
  private Inputs() {}

  public static String email(String value) {
    return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
  }

  public static String text(Object value) {
    return Objects.toString(value, "").trim();
  }

  public static String textOr(Object value, String fallback) {
    String text = text(value);
    return text.isEmpty() ? fallback : text;
  }

  /** Accepts an empty value or an HTTPS URL of at most 2048 characters. */
  public static String httpsImageUrl(Object value) {
    String url = text(value);
    if (!url.isEmpty() && (!url.startsWith("https://") || url.length() > 2048 || url.chars().anyMatch(Character::isWhitespace))) {
      throw new ApiException(HttpStatus.BAD_REQUEST, "La foto debe usar una URL HTTPS válida");
    }
    return url;
  }

  public static UUID uuid(Object value, String label) {
    try {
      if (value == null) throw new IllegalArgumentException();
      return UUID.fromString(value.toString());
    } catch (IllegalArgumentException e) {
      throw new ApiException(HttpStatus.BAD_REQUEST, label + " no válido");
    }
  }
}
