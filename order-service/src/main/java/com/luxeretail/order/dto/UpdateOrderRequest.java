package com.luxeretail.order.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;

/**
 * Validated request payload for updating an existing flash-sale order's quantity or email.
 */
public record UpdateOrderRequest(
        @Min(value = 1, message = "quantity must be at least 1") int quantity,
        @Email(message = "valid email required") String customerEmail
) {
}
