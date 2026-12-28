package com.luxeretail.order.service;

import com.luxeretail.order.dto.DeliveryResponse;
import com.luxeretail.order.dto.InventoryResponse;
import com.luxeretail.order.dto.NotificationResponse;
import com.luxeretail.order.dto.OrderRequest;
import com.luxeretail.order.dto.PaymentResponse;
import com.luxeretail.order.dto.UpdateOrderRequest;
import com.luxeretail.order.model.FlashOrder;
import com.luxeretail.order.repository.OrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Orchestrates flash-sale checkout, updates, and cancellations with compensating stock safety.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OrderDownstreamClient downstreamClient;
    private final SqsOrderPublisher sqsOrderPublisher;

    public OrderService(
            OrderRepository orderRepository,
            OrderDownstreamClient downstreamClient,
            SqsOrderPublisher sqsOrderPublisher) {
        this.orderRepository = orderRepository;
        this.downstreamClient = downstreamClient;
        this.sqsOrderPublisher = sqsOrderPublisher;
    }

    public FlashOrder placeOrder(OrderRequest request) {
        validateQuantity(request.quantity());
        String reqId = normalizeBlank(request.clientRequestId());
        if (reqId != null && orderRepository.findByClientRequestId(reqId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate order submission prevented");
        }

        InventoryResponse inventory = downstreamClient.reserveStock(request.productId(), request.quantity());
        BigDecimal unitPrice = inventory.price();
        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(request.quantity()));

        try {
            PaymentResponse payment = downstreamClient.chargePayment(request.customerEmail(), total);
            DeliveryResponse delivery = downstreamClient.scheduleDelivery(
                    request.productId(), request.quantity(), request.customerEmail());
            NotificationResponse notification = downstreamClient.sendNotification(
                    request.customerEmail(),
                    "Order confirmed for " + request.quantity() + "x " + inventory.name()
                            + " | Total: LKR " + total + " | Tracking: " + delivery.trackingNumber());
            String sqsMessageId = sqsOrderPublisher.publishOrderEvent(
                    request.productId(), request.quantity(), request.customerEmail());

            FlashOrder order = new FlashOrder(
                    request.productId(),
                    request.quantity(),
                    request.customerEmail(),
                    total,
                    "CONFIRMED_AND_QUEUED",
                    payment.paymentId(),
                    delivery.trackingNumber(),
                    notification.notificationId(),
                    sqsMessageId);
            order.setProductName(inventory.name());
            order.setUnitPrice(unitPrice);
            order.setProductImage(inventory.imageUrl());
            order.setClientRequestId(reqId);
            return orderRepository.save(order);
        } catch (RuntimeException ex) {
            compensateRestock(request.productId(), request.quantity(), ex);
            throw ex;
        }
    }

    public List<FlashOrder> findAll() {
        List<FlashOrder> orders = orderRepository.findActiveOrdersNewestFirst();
        boolean needsEnrichment = orders.stream().anyMatch(o ->
                o.getProductName() == null || o.getUnitPrice() == null || o.getProductImage() == null);
        if (!needsEnrichment) {
            return orders;
        }

        Map<String, InventoryResponse> catalogById = Map.of();
        try {
            catalogById = downstreamClient.getAllProducts().stream()
                    .collect(Collectors.toMap(InventoryResponse::productId, Function.identity(), (a, b) -> a));
        } catch (RuntimeException ex) {
            log.warn("Could not enrich legacy orders from inventory-service: {}", ex.getMessage());
        }

        for (FlashOrder order : orders) {
            InventoryResponse product = catalogById.get(order.getProductId());
            if (order.getProductName() == null) {
                order.setProductName(product != null ? product.name() : order.getProductId());
            }
            if (order.getProductImage() == null && product != null) {
                order.setProductImage(product.imageUrl());
            }
            if (order.getUnitPrice() == null) {
                if (product != null && product.price() != null) {
                    order.setUnitPrice(product.price());
                } else if (order.getQuantity() > 0 && order.getTotalAmount() != null) {
                    order.setUnitPrice(order.getTotalAmount()
                            .divide(BigDecimal.valueOf(order.getQuantity()), 2, RoundingMode.HALF_UP));
                }
            }
        }
        return orders;
    }

    public FlashOrder findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
    }

    @Transactional
    public FlashOrder updateOrder(Long id, UpdateOrderRequest request) {
        validateQuantity(request.quantity());
        FlashOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
        ensureModifiable(order, "modify");

        InventoryResponse product = downstreamClient.getProduct(order.getProductId());
        BigDecimal unitPrice = resolveUnitPrice(order, product);

        int oldQuantity = order.getQuantity();
        int newQuantity = request.quantity();
        int delta = newQuantity - oldQuantity;

        if (delta > 0) {
            downstreamClient.reserveStock(order.getProductId(), delta);
        } else if (delta < 0) {
            downstreamClient.restock(order.getProductId(), -delta);
        }

        try {
            BigDecimal newTotal = unitPrice.multiply(BigDecimal.valueOf(newQuantity));
            order.setQuantity(newQuantity);
            order.setUnitPrice(unitPrice);
            order.setTotalAmount(newTotal);
            order.setProductName(product.name());
            order.setProductImage(product.imageUrl());
            String updatedEmail = normalizeBlank(request.customerEmail());
            if (updatedEmail != null) {
                order.setCustomerEmail(updatedEmail);
            }
            order.setStatus("UPDATED");
            order.setUpdatedAt(Instant.now());

            FlashOrder saved = orderRepository.save(order);
            notifyBestEffort(
                    saved.getCustomerEmail(),
                    "Order #" + saved.getId() + " updated to " + newQuantity + "x " + product.name()
                            + " | New Total: LKR " + newTotal);
            return saved;
        } catch (RuntimeException ex) {
            if (delta > 0) {
                compensateRestock(order.getProductId(), delta, ex);
            } else if (delta < 0) {
                compensateReserve(order.getProductId(), -delta, ex);
            }
            throw ex;
        }
    }

    @Transactional
    public Map<String, Object> deleteOrder(Long id) {
        FlashOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
        ensureModifiable(order, "cancel");

        downstreamClient.restock(order.getProductId(), order.getQuantity());

        try {
            order.setStatus("CANCELLED");
            order.setDeleted(Boolean.TRUE);
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);

            notifyBestEffort(
                    order.getCustomerEmail(),
                    "Order #" + order.getId() + " cancelled and " + order.getQuantity() + " unit(s) restored to stock.");

            return Map.of(
                    "orderId", order.getId(),
                    "status", "CANCELLED",
                    "restoredQuantity", order.getQuantity(),
                    "message", "Order cancelled and stock restored successfully.");
        } catch (RuntimeException ex) {
            compensateReserve(order.getProductId(), order.getQuantity(), ex);
            throw ex;
        }
    }

    private void ensureModifiable(FlashOrder order, String action) {
        if (Boolean.TRUE.equals(order.getDeleted()) || "CANCELLED".equalsIgnoreCase(order.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Cannot " + action + " an already cancelled order (#" + order.getId() + ")");
        }
        if ("COMPLETED".equalsIgnoreCase(order.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Cannot " + action + " a completed order (#" + order.getId() + ")");
        }
    }

    private BigDecimal resolveUnitPrice(FlashOrder order, InventoryResponse product) {
        if (product != null && product.price() != null) {
            return product.price();
        }
        if (order.getUnitPrice() != null) {
            return order.getUnitPrice();
        }
        return order.getTotalAmount().divide(BigDecimal.valueOf(order.getQuantity()), 2, RoundingMode.HALF_UP);
    }

    private void compensateRestock(String productId, int quantity, RuntimeException cause) {
        try {
            downstreamClient.restock(productId, quantity);
            log.info("Compensating restock succeeded: productId={} quantity={}", productId, quantity);
        } catch (RuntimeException restockEx) {
            log.error("Compensating restock failed after error ({}): {}", cause.getMessage(), restockEx.getMessage());
        }
    }

    private void compensateReserve(String productId, int quantity, RuntimeException cause) {
        try {
            downstreamClient.reserveStock(productId, quantity);
            log.info("Compensating re-reserve succeeded: productId={} quantity={}", productId, quantity);
        } catch (RuntimeException reserveEx) {
            log.error("Compensating re-reserve failed after error ({}): {}", cause.getMessage(), reserveEx.getMessage());
        }
    }

    private void notifyBestEffort(String email, String message) {
        try {
            downstreamClient.sendNotification(email, message);
        } catch (RuntimeException ex) {
            log.warn("Notification dispatch failed (non-blocking): {}", ex.getMessage());
        }
    }
private void validateQuantity(int quantity) {
    if (quantity <= 0) {
        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Order quantity must be greater than zero");
    }
}
    private static String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
