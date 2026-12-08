package co.domiflow.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request bodies for the merchant portal (/api/my/**). */
public final class MerchantRequests {
  private MerchantRequests() {}

  public record Availability(@NotNull(message = "Indica si el comercio está abierto") Boolean open) {}

  public record Product(
    @NotBlank(message = "Escribe el nombre del producto") @Size(max = 150, message = "El nombre es demasiado largo") String name,
    @Size(max = 1000, message = "La descripción es demasiado larga") String description,
    @NotNull(message = "Escribe el precio") @Min(value = 0, message = "El precio no puede ser negativo") @Max(value = 100_000_000, message = "El precio es demasiado alto") Integer price,
    @Size(max = 80, message = "Categoría no válida") String category,
    @Size(max = 16, message = "Emoji no válido") String emoji,
    @Size(max = 2048, message = "La foto debe usar una URL HTTPS válida") String imageUrl,
    @Min(value = 0, message = "El stock no puede ser negativo") @Max(value = 1_000_000, message = "El stock es demasiado alto") Integer stock,
    Boolean active) {}

  public record Stock(
    @NotNull(message = "Escribe el stock") @Min(value = 0, message = "El stock no puede ser negativo") @Max(value = 1_000_000, message = "El stock es demasiado alto") Integer stock) {}

  public record Category(
    @NotBlank(message = "Escribe el nombre de la categoría") @Size(max = 80, message = "El nombre de la categoría es demasiado largo") String name) {}
}
