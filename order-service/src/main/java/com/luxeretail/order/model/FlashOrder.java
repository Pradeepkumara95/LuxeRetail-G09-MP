package com.luxeretail.order.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents a flash-sale customer order orchestrated across all 5 microservices.
 */
@Entity
@Table(name = "flash_orders")
public class FlashOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String productId;

    @Column(length = 160)
    private String productName;

    @Column(precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(length = 512)
    private String productImage;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private String customerEmail;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 32)
    private String status;

    @Column(length = 64)
    private String paymentId;

    @Column(length = 64)
    private String trackingNumber;

    @Column(length = 64)
    private String notificationId;

    @Column(length = 128)
    private String sqsMessageId;

    @Column(length = 64, unique = true)
    private String clientRequestId;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant updatedAt;

    private Boolean deleted = Boolean.FALSE;

    protected FlashOrder() {
    }

    public FlashOrder(
            String productId,
            int quantity,
            String customerEmail,
            BigDecimal totalAmount,
            String status,
            String paymentId,
            String trackingNumber,
            String notificationId,
            String sqsMessageId) {
        this.productId = productId;
        this.quantity = quantity;
        this.customerEmail = customerEmail;
        this.totalAmount = totalAmount;
        this.status = status;
        this.paymentId = paymentId;
        this.trackingNumber = trackingNumber;
        this.notificationId = notificationId;
        this.sqsMessageId = sqsMessageId;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
        this.deleted = Boolean.FALSE;
    }

    public Long getId() {
        return id;
    }

    public String getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public String getProductImage() {
        return productImage;
    }

    public void setProductImage(String productImage) {
        this.productImage = productImage;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPaymentId() {
        return paymentId;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public String getSqsMessageId() {
        return sqsMessageId;
    }

    public String getClientRequestId() {
        return clientRequestId;
    }

    public void setClientRequestId(String clientRequestId) {
        this.clientRequestId = clientRequestId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Boolean getDeleted() {
        return deleted;
    }

    public void setDeleted(Boolean deleted) {
        this.deleted = deleted;
    }
}
