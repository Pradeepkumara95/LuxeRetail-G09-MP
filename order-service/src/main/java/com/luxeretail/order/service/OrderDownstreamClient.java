package com.luxeretail.order.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luxeretail.order.dto.DeliveryResponse;
import com.luxeretail.order.dto.InventoryResponse;
import com.luxeretail.order.dto.NotificationResponse;
import com.luxeretail.order.dto.PaymentResponse;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

/**
 * Communicates with inventory-service, payment-service, delivery-service, and
 * notification-service using logical Eureka service names.
 */
@Service
public class OrderDownstreamClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    public OrderDownstreamClient(RestTemplate restTemplate, ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    public InventoryResponse getProduct(String productId) {
        String url = "http://inventory-service/api/inventory/" + productId;
        return getViaEureka("inventory-service", url, InventoryResponse.class);
    }

    public List<InventoryResponse> getAllProducts() {
        String url = "http://inventory-service/api/inventory";
        InventoryResponse[] items = getViaEureka("inventory-service", url, InventoryResponse[].class);
        return Arrays.asList(items);
    }

    public InventoryResponse reserveStock(String productId, int quantity) {
        String url = "http://inventory-service/api/inventory/" + productId + "/reserve?quantity=" + quantity;
        return postViaEureka("inventory-service", url, null, InventoryResponse.class);
    }

    public InventoryResponse restock(String productId, int quantity) {
        String url = "http://inventory-service/api/inventory/" + productId + "/restock?quantity=" + quantity;
        return postViaEureka("inventory-service", url, null, InventoryResponse.class);
    }

    public PaymentResponse chargePayment(String customerEmail, BigDecimal amount) {
        return postViaEureka(
                "payment-service",
                "http://payment-service/api/payments/charge",
                Map.of("customerEmail", customerEmail, "amount", amount),
                PaymentResponse.class);
    }

    public DeliveryResponse scheduleDelivery(String productId, int quantity, String customerEmail) {
        return postViaEureka(
                "delivery-service",
                "http://delivery-service/api/deliveries/schedule",
                Map.of("productId", productId, "quantity", quantity, "customerEmail", customerEmail),
                DeliveryResponse.class);
    }

    public NotificationResponse sendNotification(String recipientEmail, String message) {
        return postViaEureka(
                "notification-service",
                "http://notification-service/api/notifications/send",
                Map.of("recipientEmail", recipientEmail, "message", message),
                NotificationResponse.class);
    }

    private <T> T getViaEureka(String serviceName, String url, Class<T> responseType) {
        try {
            T response = restTemplate.getForObject(url, responseType);
            if (response == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty response from " + serviceName);
            }
            return response;
        } catch (HttpStatusCodeException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), extractMessage(ex), ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    serviceName + " unreachable via Eureka: " + ex.getMessage(),
                    ex);
        }
    }

    private <T> T postViaEureka(String serviceName, String url, Object body, Class<T> responseType) {
        try {
            T response = restTemplate.postForObject(url, body, responseType);
            if (response == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty response from " + serviceName);
            }
            return response;
        } catch (HttpStatusCodeException ex) {
            throw new ResponseStatusException(ex.getStatusCode(), extractMessage(ex), ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    serviceName + " unreachable via Eureka: " + ex.getMessage(),
                    ex);
        }
    }

    private String extractMessage(HttpStatusCodeException ex) {
        String body = ex.getResponseBodyAsString();
        if (body == null || body.isBlank()) {
            return ex.getStatusText();
        }
        try {
            JsonNode node = objectMapper.readTree(body);
            if (node.hasNonNull("message") && !node.get("message").asText().isBlank()) {
                return node.get("message").asText();
            }
        } catch (Exception ignored) {
            // Fall through to raw body when downstream response is not JSON.
        }
        return body;
    }
}
