package com.cafe.inventory;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class InventoryTest extends IntegrationTest {

    @Test
    void paidSaleConsumesRecipeOnce() throws Exception {
        String admin = admin();
        String milk = send(post("/api/inventory/ingredients"), admin,
                Map.of("name", "Lait " + System.nanoTime(), "unit", "L", "minimumQuantity", 0.5)).text("id");
        send(post("/api/inventory/ingredients/" + milk + "/movements"), admin, Map.of("type", "IN", "quantity", 1));
        String product = newProduct(20);
        send(put("/api/inventory/recipes/" + product), admin,
                Map.of("items", List.of(Map.of("ingredientId", milk, "quantity", 0.2))));

        String order = takeAway(admin, product, 3).text("id");
        send(post("/api/orders/" + order + "/payments"), admin,
                Map.of("amount", 60, "method", "CARD", "idempotencyKey", order));

        fetch("/api/inventory/ingredients", admin).body().forEach(i -> {
            if (i.get("id").asText().equals(milk)) {
                assertThat(i.get("currentQuantity").asDouble()).isEqualTo(0.4);
                assertThat(i.get("low").asBoolean()).isTrue();
            }
        });
    }
}
