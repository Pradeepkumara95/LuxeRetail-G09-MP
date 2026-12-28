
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
 * Main business logic of the Order Microservice.
 * Manages checkout, order updates, cancellations,
 * inter-service communication and stock compensation.
 */
@Service
public class OrderService {

    // Logger for monitoring application events and failures
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    // Handles database operations
    private final OrderRepository orderRepository;

    // Handles communication with other microservices
    private final OrderDownstreamClient downstreamClient;

    // Publishes order events to AWS SQS
    private final SqsOrderPublisher sqsOrderPublisher;

    // Constructor-based dependency injection
    public OrderService(
            OrderRepository orderRepository,
            OrderDownstreamClient downstreamClient,
            SqsOrderPublisher sqsOrderPublisher) {
        this.orderRepository = orderRepository;
        this.downstreamClient = downstreamClient;
        this.sqsOrderPublisher = sqsOrderPublisher;
    }

    // CREATE ORDER: Coordinates the complete checkout process
    public FlashOrder placeOrder(OrderRequest request) {

        // Validates the requested quantity
        validateQuantity(request.quantity());

        // Checks the client request ID to prevent duplicate orders
        String reqId = normalizeBlank(request.clientRequestId());
        if (reqId != null && orderRepository.findByClientRequestId(reqId).isPresent()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Duplicate order submission prevented");
        }

        // Reserves the requested stock through Inventory Service
        InventoryResponse inventory = downstreamClient.reserveStock(
                request.productId(), request.quantity());

        // Calculates the total order amount using BigDecimal
        BigDecimal unitPrice = inventory.price();
        BigDecimal total = unitPrice.multiply(
                BigDecimal.valueOf(request.quantity()));

        try {

            // Communicates with Payment Service
            PaymentResponse payment = downstreamClient.chargePayment(
                    request.customerEmail(), total);

            // Communicates with Delivery Service
            DeliveryResponse delivery = downstreamClient.scheduleDelivery(
                    request.productId(), request.quantity(), request.customerEmail());

            // Sends order confirmation through Notification Service
            NotificationResponse notification = downstreamClient.sendNotification(
                    request.customerEmail(),
                    "Order confirmed for " + request.quantity() + "x " + inventory.name()
                            + " | Total: LKR " + total
                            + " | Tracking: " + delivery.trackingNumber());

            // Publishes an order event to AWS SQS for asynchronous processing
            String sqsMessageId = sqsOrderPublisher.publishOrderEvent(
                    request.productId(), request.quantity(), request.customerEmail());

            // Creates the order entity with downstream response details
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

            // Stores additional product and request information
            order.setProductName(inventory.name());
            order.setUnitPrice(unitPrice);
            order.setProductImage(inventory.imageUrl());
            order.setClientRequestId(reqId);

            // Saves the completed order in the database
            return orderRepository.save(order);

        } catch (RuntimeException ex) {

            // Attempts to restore reserved stock if checkout fails
            compensateRestock(request.productId(), request.quantity(), ex);
            throw ex;
        }
    }

    // READ ORDERS: Retrieves active orders, newest first
    public List<FlashOrder> findAll() {
        List<FlashOrder> orders = orderRepository.findActiveOrdersNewestFirst();

        // Checks whether older orders have missing product information
        boolean needsEnrichment = orders.stream().anyMatch(o ->
                o.getProductName() == null
                        || o.getUnitPrice() == null
                        || o.getProductImage() == null);

        if (!needsEnrichment) {
            return orders;
        }

        // Retrieves product information from Inventory Service
        Map<String, InventoryResponse> catalogById = Map.of();

        try {
            catalogById = downstreamClient.getAllProducts().stream()
                    .collect(Collectors.toMap(
                            InventoryResponse::productId,
                            Function.identity(),
                            (a, b) -> a));
        } catch (RuntimeException ex) {

            // Logs the failure without stopping order retrieval
            log.warn("Could not enrich legacy orders from inventory-service: {}",
                    ex.getMessage());
        }

        // Fills missing product information for older orders
        for (FlashOrder order : orders) {
            InventoryResponse product = catalogById.get(order.getProductId());

            if (order.getProductName() == null) {
                order.setProductName(
                        product != null ? product.name() : order.getProductId());
            }

            if (order.getProductImage() == null && product != null) {
                order.setProductImage(product.imageUrl());
            }

            // Resolves missing unit price using catalog or order information
            if (order.getUnitPrice() == null) {
                if (product != null && product.price() != null) {
                    order.setUnitPrice(product.price());
                } else if (order.getQuantity() > 0
                        && order.getTotalAmount() != null) {
                    order.setUnitPrice(order.getTotalAmount()
                            .divide(BigDecimal.valueOf(order.getQuantity()),
                                    2, RoundingMode.HALF_UP));
                }
            }
        }

        return orders;
    }

    // READ SINGLE ORDER: Returns HTTP 404 if the order does not exist
    public FlashOrder findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found: " + id));
    }

    // UPDATE ORDER: Executes database changes within a transaction
    @Transactional
    public FlashOrder updateOrder(Long id, UpdateOrderRequest request) {

        // Validates the updated quantity
        validateQuantity(request.quantity());

        // Retrieves the order using the repository's update query
        FlashOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found: " + id));

        // Prevents modification of cancelled or completed orders
        ensureModifiable(order, "modify");

        // Retrieves current product information and unit price
        InventoryResponse product = downstreamClient.getProduct(
                order.getProductId());
        BigDecimal unitPrice = resolveUnitPrice(order, product);

        // Calculates the difference between old and new quantities
        int oldQuantity = order.getQuantity();
        int newQuantity = request.quantity();
        int delta = newQuantity - oldQuantity;

        // Reserves additional stock when quantity increases
        if (delta > 0) {
            downstreamClient.reserveStock(order.getProductId(), delta);

        // Restores stock when quantity decreases
        } else if (delta < 0) {
            downstreamClient.restock(order.getProductId(), -delta);
        }

        try {

            // Recalculates the total amount and updates order details
            BigDecimal newTotal = unitPrice.multiply(
                    BigDecimal.valueOf(newQuantity));

            order.setQuantity(newQuantity);
            order.setUnitPrice(unitPrice);
            order.setTotalAmount(newTotal);
            order.setProductName(product.name());
            order.setProductImage(product.imageUrl());

            // Updates the customer email if a new value is provided
            String updatedEmail = normalizeBlank(request.customerEmail());

            if (updatedEmail != null) {
                order.setCustomerEmail(updatedEmail);
            }

            // Updates order status and timestamp
            order.setStatus("UPDATED");
            order.setUpdatedAt(Instant.now());

            // Saves the updated order
            FlashOrder saved = orderRepository.save(order);

            // Sends an update notification without failing on notification errors
            notifyBestEffort(
                    saved.getCustomerEmail(),
                    "Order #" + saved.getId() + " updated to "
                            + newQuantity + "x " + product.name()
                            + " | New Total: LKR " + newTotal);

            return saved;

        } catch (RuntimeException ex) {

            // Attempts to reverse stock changes if the update fails
            if (delta > 0) {
                compensateRestock(order.getProductId(), delta, ex);
            } else if (delta < 0) {
                compensateReserve(order.getProductId(), -delta, ex);
            }

            throw ex;
        }
    }

    // DELETE ORDER: Cancels the order and restores reserved stock
    @Transactional
    public Map<String, Object> deleteOrder(Long id) {

        // Retrieves the order or returns HTTP 404
        FlashOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found: " + id));

        // Checks whether the order can be cancelled
        ensureModifiable(order, "cancel");

        // Returns the ordered quantity to Inventory Service
        downstreamClient.restock(
                order.getProductId(), order.getQuantity());

        try {

            // Performs a soft delete instead of removing the database record
            order.setStatus("CANCELLED");
            order.setDeleted(Boolean.TRUE);
            order.setUpdatedAt(Instant.now());

            orderRepository.save(order);

            // Sends cancellation notification
            notifyBestEffort(
                    order.getCustomerEmail(),
                    "Order #" + order.getId() + " cancelled and "
                            + order.getQuantity()
                            + " unit(s) restored to stock.");

            // Returns the cancellation result to the client
            return Map.of(
                    "orderId", order.getId(),
                    "status", "CANCELLED",
                    "restoredQuantity", order.getQuantity(),
                    "message", "Order cancelled and stock restored successfully.");

        } catch (RuntimeException ex) {

            // Attempts to reserve stock again if cancellation fails
            compensateReserve(
                    order.getProductId(), order.getQuantity(), ex);

            throw ex;
        }
    }

    // Prevents invalid modifications to cancelled or completed orders
    private void ensureModifiable(FlashOrder order, String action) {

        if (Boolean.TRUE.equals(order.getDeleted())
                || "CANCELLED".equalsIgnoreCase(order.getStatus())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot " + action
                            + " an already cancelled order (#"
                            + order.getId() + ")");
        }

        if ("COMPLETED".equalsIgnoreCase(order.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot " + action + " a completed order (#"
                            + order.getId() + ")");
        }
    }

    // Resolves unit price using available product or order information
    private BigDecimal resolveUnitPrice(
            FlashOrder order, InventoryResponse product) {

        if (product != null && product.price() != null) {
            return product.price();
        }

        if (order.getUnitPrice() != null) {
            return order.getUnitPrice();
        }

        return order.getTotalAmount().divide(
                BigDecimal.valueOf(order.getQuantity()),
                2, RoundingMode.HALF_UP);
    }

    // COMPENSATION: Attempts to restore stock after a failed operation
    private void compensateRestock(
            String productId, int quantity, RuntimeException cause) {

        try {
            downstreamClient.restock(productId, quantity);

            log.info(
                    "Compensating restock succeeded: productId={} quantity={}",
                    productId, quantity);

        } catch (RuntimeException restockEx) {

            // Logs compensation failure for investigation
            log.error(
                    "Compensating restock failed after error ({}): {}",
                    cause.getMessage(), restockEx.getMessage());
        }
    }

    // COMPENSATION: Attempts to reverse a previous stock restoration
    private void compensateReserve(
            String productId, int quantity, RuntimeException cause) {

        try {
            downstreamClient.reserveStock(productId, quantity);

            log.info(
                    "Compensating re-reserve succeeded: productId={} quantity={}",
                    productId, quantity);

        } catch (RuntimeException reserveEx) {
            log.error(
                    "Compensating re-reserve failed after error ({}): {}",
                    cause.getMessage(), reserveEx.getMessage());
        }
    }

    // Sends notifications without propagating notification failures
    private void notifyBestEffort(String email, String message) {

        try {
            downstreamClient.sendNotification(email, message);

        } catch (RuntimeException ex) {
            log.warn(
                    "Notification dispatch failed (non-blocking): {}",
                    ex.getMessage());
        }
    }

    // INPUT VALIDATION: Rejects zero or negative order quantities
    private void validateQuantity(int quantity) {

        if (quantity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order quantity must be greater than zero");
        }
    }

    // Converts empty input values to null and removes extra spaces
    private static String normalizeBlank(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
