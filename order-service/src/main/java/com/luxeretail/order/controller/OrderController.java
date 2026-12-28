
package com.luxeretail.order.controller;

import com.luxeretail.order.dto.OrderRequest;
import com.luxeretail.order.dto.UpdateOrderRequest;
import com.luxeretail.order.model.FlashOrder;
import com.luxeretail.order.service.OrderService;
import jakarta.validation.Valid;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller for managing flash-sale orders.
 * Supports CRUD operations and Eureka service discovery diagnostics.
 */

// Handles HTTP requests and returns REST API responses
@RestController

// Defines the base URL for all Order Service endpoints
@RequestMapping("/api/orders")

// Allows cross-origin requests from frontend applications
@CrossOrigin(origins = "*")
public class OrderController {

    // List of expected microservices in the LuxeRetail system
    private static final List<String> EXPECTED_MICROSERVICES = List.of(
            "inventory-service",
            "order-service",
            "payment-service",
            "notification-service",
            "delivery-service"
    );

    // Service layer responsible for order business logic
    private final OrderService orderService;

    // Used to discover registered microservices through Eureka
    private final DiscoveryClient discoveryClient;

    // Constructor-based dependency injection
    public OrderController(OrderService orderService,
                           DiscoveryClient discoveryClient) {
        this.orderService = orderService;
        this.discoveryClient = discoveryClient;
    }

    // CREATE: Creates a new order using an HTTP POST request
    // @Valid validates the incoming order request
    // Returns HTTP 201 Created when successful
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FlashOrder createOrder(
            @Valid @RequestBody OrderRequest request) {
        return orderService.placeOrder(request);
    }

    // READ: Retrieves all existing orders
    @GetMapping
    public List<FlashOrder> listOrders() {
        return orderService.findAll();
    }

    // READ: Retrieves a specific order using its ID
    @GetMapping("/{id}")
    public FlashOrder getOrder(@PathVariable Long id) {
        return orderService.findById(id);
    }

    // UPDATE: Updates an existing order using its ID
    // Validates the updated order details before processing
    @PutMapping("/{id}")
    public FlashOrder updateOrder(
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrderRequest request) {
        return orderService.updateOrder(id, request);
    }

    // DELETE: Handles order cancellation or deletion
    @DeleteMapping("/{id}")
    public Map<String, Object> deleteOrder(@PathVariable Long id) {
        return orderService.deleteOrder(id);
    }

    // EUREKA: Checks the discovery status of all expected microservices
    @GetMapping("/discovery-status")
    public Map<String, Object> discoveryStatus() {

        // Stores discovered instance URLs for each microservice
        Map<String, List<String>> instancesByService =
                new LinkedHashMap<>();

        // Stores the discovery status of each microservice
        Map<String, String> serviceStatus =
                new LinkedHashMap<>();

        // Checks every expected microservice
        for (String service : EXPECTED_MICROSERVICES) {

            // Retrieves registered service instances from Eureka
            List<String> uris = discoveryClient.getInstances(service)
                    .stream()
                    .map(ServiceInstance::getUri)
                    .map(Object::toString)
                    .toList();

            // Stores the discovered instance URLs
            instancesByService.put(service, uris);

            // Marks whether the microservice is discovered
            serviceStatus.put(service,
                    uris.isEmpty() ? "NOT_DISCOVERED" : "DISCOVERED");
        }

        // Returns registered services, instance URLs,
        // individual statuses and overall discovery status
        return Map.of(
                "registeredServices", discoveryClient.getServices(),
                "microserviceInstances", instancesByService,
                "serviceStatus", serviceStatus,
                "allServicesDiscovered",
                serviceStatus.values().stream()
                        .allMatch("DISCOVERED"::equals)
        );
    }
}
