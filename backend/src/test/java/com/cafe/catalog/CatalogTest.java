package com.cafe.catalog;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class CatalogTest extends IntegrationTest {

    @Test
    void managerCreatesAndArchivesProductButWaiterCannot() throws Exception {
        String manager = employee("MANAGER");
        String category = fetch("/api/categories", manager).body().get(0).get("id").asText();
        Map<String, Object> product = Map.of("categoryId", category, "name", "Espresso " + System.nanoTime(),
                "salePrice", 12, "promoPrice", 10, "available", true);

        assertThat(send(post("/api/products"), employee("WAITER"), product).status()).isEqualTo(403);
        Reply created = send(post("/api/products"), manager, product);
        assertThat(created.status()).isEqualTo(201);
        assertThat(created.body().get("currentPrice").asDouble()).isEqualTo(10);

        assertThat(send(delete("/api/categories/" + category), manager, null).status()).isEqualTo(409);
        assertThat(send(delete("/api/products/" + created.text("id")), manager, null).status()).isEqualTo(204);
    }

    @Test
    void menuIsSeeded() throws Exception {
        String admin = admin();
        var names = fetch("/api/products", admin).body().findValuesAsText("name");
        assertThat(names).contains("Café noir", "Jus d'orange", "Omelette au fromage", "Petit déjeuner Dos Olivos");
        assertThat(fetch("/api/supplements", admin).body().findValuesAsText("name"))
                .contains("Extra 5 DH", "Extra 10 DH");
    }
}
