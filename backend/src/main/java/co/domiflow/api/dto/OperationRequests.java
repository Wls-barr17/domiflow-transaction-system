package co.domiflow.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request bodies for orders, ratings and deliveries. */
public final class OperationRequests {
  private OperationRequests() {}

  public record StatusChange(@NotBlank(message = "Indica el nuevo estado") @Size(max = 40, message = "Estado no válido") String status) {}

  public record Rating(
    @NotNull(message = "La calificación debe estar entre 1 y 5") @Min(value = 1, message = "La calificación debe estar entre 1 y 5") @Max(value = 5, message = "La calificación debe estar entre 1 y 5") Integer merchant,
    @NotNull(message = "La calificación debe estar entre 1 y 5") @Min(value = 1, message = "La calificación debe estar entre 1 y 5") @Max(value = 5, message = "La calificación debe estar entre 1 y 5") Integer courier,
    @Size(max = 500, message = "El comentario puede tener máximo 500 caracteres") String comment) {}

  public record CourierAvailability(@NotNull(message = "Indica tu disponibilidad") Boolean available) {}
}
