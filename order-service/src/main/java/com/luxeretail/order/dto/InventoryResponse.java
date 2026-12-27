package com.luxeretail.order.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InventoryResponse(
        String productId,
        String name,
        BigDecimal price,
        int availableStock,
        String description,
        String category,
        String packageSize,
        String imageUrl
) {
    public InventoryResponse(String productId, String name, BigDecimal price, int availableStock) {
        this(productId, name, price, availableStock, null, null, null, null);
    }
}
