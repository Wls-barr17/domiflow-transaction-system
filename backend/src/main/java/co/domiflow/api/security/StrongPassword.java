package co.domiflow.api.security;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Password policy: 8 to 72 UTF-8 bytes (bcrypt ignores anything after byte 72),
 * at least one letter and one digit. Null is left to {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = StrongPasswordValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface StrongPassword {
  String message() default "La contraseña debe tener entre 8 y 72 caracteres e incluir letras y números";
  Class<?>[] groups() default {};
  Class<? extends Payload>[] payload() default {};
}
