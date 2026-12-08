package co.domiflow.api.dto;

import co.domiflow.api.common.Roles;
import co.domiflow.api.security.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Request bodies for /api/admin/**. JSON field names match the React CRM forms. */
public final class AdminRequests {
  private AdminRequests() {}

  public record CreateUser(
    @NotBlank(message = "Escribe el nombre completo") @Size(min = 3, max = 120, message = "El nombre debe tener entre 3 y 120 caracteres") String name,
    @NotBlank(message = "Escribe el correo") @Email(message = "Correo no válido") @Size(max = 254, message = "Correo no válido") String email,
    @NotBlank(message = "Escribe una contraseña") @StrongPassword String password,
    @Size(max = 30, message = "El teléfono es demasiado largo") String phone,
    @NotBlank(message = "Rol no válido") @Pattern(regexp = Roles.PATTERN, message = "Rol no válido") String role) {}

  public record ChangeRole(
    @NotBlank(message = "Rol no válido") @Pattern(regexp = Roles.PATTERN, message = "Rol no válido") String role) {}

  public record SetActive(@NotNull(message = "Indica si el registro queda activo") Boolean active) {}

  public record Employee(
    @NotBlank(message = "Escribe el nombre del empleado") @Size(min = 3, max = 150, message = "El nombre debe tener entre 3 y 150 caracteres") String name,
    @NotBlank(message = "Elige el tipo de vinculación") @Pattern(regexp = "DIRECTO|INDIRECTO", message = "Tipo de empleado no válido") String type,
    @NotBlank(message = "Escribe el cargo") @Size(max = 120, message = "El cargo es demasiado largo") String position,
    @NotBlank(message = "Escribe el documento") @Size(max = 40, message = "El documento es demasiado largo") String document) {}

  public record CreateMerchant(
    @NotBlank(message = "Escribe el nombre del comercio") @Size(min = 2, max = 150, message = "El nombre debe tener entre 2 y 150 caracteres") String name,
    @NotBlank(message = "Selecciona la categoría del comercio") @Size(max = 60, message = "Categoría no válida") String category,
    @Size(max = 16, message = "Emoji no válido") String emoji,
    @Size(max = 2048, message = "La foto debe usar una URL HTTPS válida") String imageUrl,
    @Size(max = 1000, message = "La descripción es demasiado larga") String description,
    @Min(value = 0, message = "El domicilio no puede ser negativo") @Max(value = 1_000_000, message = "El domicilio es demasiado alto") Integer deliveryFee,
    @NotBlank(message = "Escribe el nombre del propietario") @Size(min = 3, max = 120, message = "El nombre del propietario debe tener entre 3 y 120 caracteres") String ownerName,
    @NotBlank(message = "Escribe el correo del propietario") @Email(message = "Correo del propietario no válido") @Size(max = 254, message = "Correo no válido") String ownerEmail,
    @NotBlank(message = "Escribe la contraseña del propietario") @StrongPassword String ownerPassword) {}

  public record AssignDelivery(@NotNull(message = "Repartidor no válido") UUID courierId) {}
}
