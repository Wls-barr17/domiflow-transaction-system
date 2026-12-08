package co.domiflow.api.security;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {
  public static final int MIN_LENGTH = 8;
  public static final int MAX_BYTES = 72;

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    return value == null || isStrong(value);
  }

  public static boolean isStrong(String value) {
    if (value.length() < MIN_LENGTH || value.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) return false;
    if (value.isBlank()) return false;
    boolean letter = value.codePoints().anyMatch(Character::isLetter);
    boolean digit = value.codePoints().anyMatch(Character::isDigit);
    return letter && digit;
  }
}
