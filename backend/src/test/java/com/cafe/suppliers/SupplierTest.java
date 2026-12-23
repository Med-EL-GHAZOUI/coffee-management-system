package com.cafe.suppliers;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class SupplierTest extends IntegrationTest {

    @Test
    void purchaseIsReceivedOnce() throws Exception {
        String keeper = employee("STOCK_KEEPER");
        String coffee = send(post("/api/inventory/ingredients"), keeper,
                Map.of("name", "Café " + System.nanoTime(), "unit", "kg", "minimumQuantity", 1)).text("id");
        String supplier = send(post("/api/suppliers"), keeper,
                Map.of("name", "Torréfacteur " + System.nanoTime(), "active", true)).text("id");
        String purchase = send(post("/api/purchases"), keeper, Map.of("supplierId", supplier,
                "items", List.of(Map.of("ingredientId", coffee, "quantity", 5, "unitPrice", 90)))).text("id");

        assertThat(send(post("/api/purchases/" + purchase + "/receive"), keeper, null).status()).isEqualTo(204);
        assertThat(send(post("/api/purchases/" + purchase + "/receive"), keeper, null).status()).isEqualTo(409);
    }
}
