package com.luxeretail.order;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luxeretail.order.dto.DeliveryResponse;
import com.luxeretail.order.dto.InventoryResponse;
import com.luxeretail.order.dto.NotificationResponse;
import com.luxeretail.order.dto.PaymentResponse;
import com.luxeretail.order.service.OrderDownstreamClient;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
        "eureka.client.enabled=false"
})
@AutoConfigureMockMvc
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OrderDownstreamClient downstreamClient;

    @Test
    void shouldOrchestrateAllMicroservicesAndReturnDiscoveryStatus() throws Exception {
        when(downstreamClient.reserveStock(anyString(), anyInt()))
                .thenReturn(new InventoryResponse(
                        "RICE-KEERI-01", "Keeri Samba Rice (5kg)", new BigDecimal("1300.00"),
                        48, "Aromatic rice", "Grains & Rice", "5 kg", "/images/rice-keeri.svg"));
        when(downstreamClient.chargePayment(anyString(), any(BigDecimal.class)))
                .thenReturn(new PaymentResponse("PAY-12345678", "AUTHORIZED"));
        when(downstreamClient.scheduleDelivery(anyString(), anyInt(), anyString()))
                .thenReturn(new DeliveryResponse("TRK-87654321", "DISPATCH_SCHEDULED"));
        when(downstreamClient.sendNotification(anyString(), anyString()))
                .thenReturn(new NotificationResponse("NTF-11223344", "EMAIL"));

        String body = """
                {
                  "productId": "RICE-KEERI-01",
                  "quantity": 2,
                  "customerEmail": "buyer@luxeretail.com"
                }
                """;

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(2600.00))
                .andExpect(jsonPath("$.unitPrice").value(1300.00))
                .andExpect(jsonPath("$.productName").value("Keeri Samba Rice (5kg)"))
                .andExpect(jsonPath("$.status").value("CONFIRMED_AND_QUEUED"))
                .andExpect(jsonPath("$.paymentId").value("PAY-12345678"))
                .andExpect(jsonPath("$.trackingNumber").value("TRK-87654321"))
                .andExpect(jsonPath("$.notificationId").value("NTF-11223344"));

        mockMvc.perform(get("/api/orders/discovery-status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registeredServices").isArray())
                .andExpect(jsonPath("$.microserviceInstances.payment-service").isArray());
    }

    @Test
    void shouldMaintainExactInventoryConsistencyAcrossCreateUpdateAndDelete() throws Exception {
        AtomicInteger simulatedStock = new AtomicInteger(100);
        BigDecimal price = new BigDecimal("450.00");

        when(downstreamClient.getProduct("LENTIL-RED-01")).thenAnswer(inv ->
                new InventoryResponse("LENTIL-RED-01", "Red Lentils", price,
                        simulatedStock.get(), "Red lentils", "Pulses & Lentils", "1 kg", "/images/red-lentils.svg"));
        when(downstreamClient.getAllProducts()).thenAnswer(inv -> List.of(
                new InventoryResponse("LENTIL-RED-01", "Red Lentils", price,
                        simulatedStock.get(), "Red lentils", "Pulses & Lentils", "1 kg", "/images/red-lentils.svg")));
        when(downstreamClient.reserveStock(anyString(), anyInt())).thenAnswer(inv -> {
            int qty = inv.getArgument(1);
            int remaining = simulatedStock.addAndGet(-qty);
            return new InventoryResponse("LENTIL-RED-01", "Red Lentils", price,
                    remaining, "Red lentils", "Pulses & Lentils", "1 kg", "/images/red-lentils.svg");
        });
        when(downstreamClient.restock(anyString(), anyInt())).thenAnswer(inv -> {
            int qty = inv.getArgument(1);
            int remaining = simulatedStock.addAndGet(qty);
            return new InventoryResponse("LENTIL-RED-01", "Red Lentils", price,
                    remaining, "Red lentils", "Pulses & Lentils", "1 kg", "/images/red-lentils.svg");
        });
        when(downstreamClient.chargePayment(anyString(), any(BigDecimal.class)))
                .thenReturn(new PaymentResponse("PAY-LENTIL01", "AUTHORIZED"));
        when(downstreamClient.scheduleDelivery(anyString(), anyInt(), anyString()))
                .thenReturn(new DeliveryResponse("TRK-LENTIL01", "DISPATCH_SCHEDULED"));
        when(downstreamClient.sendNotification(anyString(), anyString()))
                .thenReturn(new NotificationResponse("NTF-LENTIL01", "EMAIL"));

        // Step 1: Buy 5 -> stock becomes 95
        String createBody = """
                {
                  "productId": "LENTIL-RED-01",
                  "quantity": 5,
                  "customerEmail": "shopper@luxeretail.com",
                  "clientRequestId": "req-lentil-1"
                }
                """;
        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(2250.00))
                .andReturn();
        Assertions.assertEquals(95, simulatedStock.get());

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long orderId = createdJson.get("id").asLong();

        // Duplicate clientRequestId must be rejected
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isConflict());
        Assertions.assertEquals(95, simulatedStock.get());

        // Step 2: Update quantity 5 -> 8 -> stock becomes 92
        mockMvc.perform(put("/api/orders/" + orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId))
                .andExpect(jsonPath("$.quantity").value(8))
                .andExpect(jsonPath("$.totalAmount").value(3600.00))
                .andExpect(jsonPath("$.status").value("UPDATED"));
        Assertions.assertEquals(92, simulatedStock.get());

        // Step 3: Update quantity 8 -> 3 -> stock becomes 97
        mockMvc.perform(put("/api/orders/" + orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(3))
                .andExpect(jsonPath("$.totalAmount").value(1350.00));
        Assertions.assertEquals(97, simulatedStock.get());

        // Step 4: Delete order -> stock becomes 100
        mockMvc.perform(delete("/api/orders/" + orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.restoredQuantity").value(3));
        Assertions.assertEquals(100, simulatedStock.get());

        // Active Recent Orders list must no longer include deleted/cancelled order
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) orderId))));

        // Duplicate delete or edit after cancellation must be blocked without restoring stock again
        mockMvc.perform(delete("/api/orders/" + orderId))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/orders/" + orderId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\": 2}"))
                .andExpect(status().isConflict());
        Assertions.assertEquals(100, simulatedStock.get());
    }

    @Test
    void shouldCompensateStockWhenPaymentFailsAndRejectInvalidQuantity() throws Exception {
        when(downstreamClient.reserveStock("TEA-CEYLON-02", 4))
                .thenReturn(new InventoryResponse(
                        "TEA-CEYLON-02", "Ceylon Black Tea", new BigDecimal("850.00"),
                        76, "Ceylon tea", "Beverages", "200 g", "/images/ceylon-tea.svg"));
        when(downstreamClient.chargePayment(anyString(), any(BigDecimal.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment gateway timeout"));

        String body = """
                {
                  "productId": "TEA-CEYLON-02",
                  "quantity": 4,
                  "customerEmail": "buyer@luxeretail.com"
                }
                """;

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadGateway());

        verify(downstreamClient, times(1)).restock("TEA-CEYLON-02", 4);

        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"TEA-CEYLON-02\",\"quantity\":0,\"customerEmail\":\"buyer@luxeretail.com\"}"))
                .andExpect(status().isBadRequest());
    }
        @Test
    void shouldRejectOrderWithInvalidEmail() throws Exception {
        mockMvc.perform(post("/api/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "productId": "TEA-CEYLON-02",
                            "quantity": 2,
                            "customerEmail": "invalid-email"
                        }
                        """))
                .andExpect(status().isBadRequest());
    }
}
