package com.luxeretail.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Represents a flash-sale product, its catalog metadata, and current stock level.
 */
@Entity
@Table(name = "inventory_items")
public class InventoryItem {

    @Id
    @Column(length = 64)
    private String productId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(nullable = false)
    private int availableStock;

    @Column(length = 500)
    private String description;

    @Column(length = 64)
    private String category;

    @Column(length = 64)
    private String packageSize;

    @Column(length = 512)
    private String imageUrl;

    protected InventoryItem() {
    }

    public InventoryItem(String productId, String name, BigDecimal price, int availableStock) {
        this.productId = productId;
        this.name = name;
        this.price = price;
        this.availableStock = availableStock;
    }

    public InventoryItem(
            String productId,
            String name,
            BigDecimal price,
            int availableStock,
            String description,
            String category,
            String packageSize,
            String imageUrl) {
        this.productId = productId;
        this.name = name;
        this.price = price;
        this.availableStock = availableStock;
        this.description = description;
        this.category = category;
        this.packageSize = packageSize;
        this.imageUrl = imageUrl;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getAvailableStock() {
        return availableStock;
    }

    public void setAvailableStock(int availableStock) {
        this.availableStock = availableStock;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getPackageSize() {
        return packageSize;
    }

    public void setPackageSize(String packageSize) {
        this.packageSize = packageSize;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}
