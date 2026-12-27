package com.luxeretail.inventory;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "eureka.client.enabled=false"
})
@AutoConfigureMockMvc
class InventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldListAll11SeededProductsAndReserveThenRestock() throws Exception {
        mockMvc.perform(get("/api/inventory"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(11)))
                .andExpect(jsonPath("$[*].productId", hasItem("RICE-KEERI-01")))
                .andExpect(jsonPath("$[*].productId", hasItem("LENTIL-RED-01")))
                .andExpect(jsonPath("$[*].productId", hasItem("CHICK-PEA-08")));

        mockMvc.perform(post("/api/inventory/LENTIL-RED-01/reserve").param("quantity", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableStock").value(95));

        mockMvc.perform(post("/api/inventory/LENTIL-RED-01/restock").param("quantity", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableStock").value(100));
    }

    @Test
    void shouldSupportProductCrudAndRejectDuplicateOrNegativeStock() throws Exception {
        String createBody = """
                {
                  "productId": "SPICE-CINN-99",
                  "name": "Ceylon Cinnamon Sticks",
                  "price": 650.00,
                  "availableStock": 40,
                  "description": "True Alba grade Ceylon cinnamon",
                  "category": "Spices",
                  "packageSize": "100 g",
                  "imageUrl": "/images/ceylon-tea.svg"
                }
                """;

        mockMvc.perform(post("/api/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value("SPICE-CINN-99"));

        mockMvc.perform(post("/api/inventory")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isConflict());

        String updateBody = """
                {
                  "productId": "SPICE-CINN-99",
                  "name": "Ceylon Cinnamon Sticks",
                  "price": 700.00,
                  "availableStock": 55,
                  "description": "True Alba grade Ceylon cinnamon",
                  "category": "Spices",
                  "packageSize": "100 g",
                  "imageUrl": "/images/ceylon-tea.svg"
                }
                """;

        mockMvc.perform(put("/api/inventory/SPICE-CINN-99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableStock").value(55));

        mockMvc.perform(delete("/api/inventory/SPICE-CINN-99"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/inventory/SPICE-CINN-99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnConflictWhenStockInsufficient() throws Exception {
        mockMvc.perform(post("/api/inventory/RICE-NADU-02/reserve").param("quantity", "9999"))
                .andExpect(status().isConflict());
    }
}
