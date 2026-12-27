package com.luxeretail.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * Validated request payload for creating or updating inventory catalog products.
 */
public record ProductRequest(
        @NotBlank(message = "productId is required") String productId,
        @NotBlank(message = "name is required") String name,
        @NotNull(message = "price is required") @DecimalMin(value = "0.01", message = "price must be greater than 0") BigDecimal price,
        @Min(value = 0, message = "availableStock cannot be negative") int availableStock,
        String description,
        String category,
        String packageSize,
        String imageUrl
) {
}
