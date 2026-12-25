package com.cafe.orders;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class OrderTest extends IntegrationTest {

    @Test
    void resendingSameIdCreatesOneOrder() throws Exception {
        String admin = admin();
        String product = newProduct(12.50);
        Map<String, Object> order = Map.of("id", UUID.randomUUID(), "orderType", "TAKE_AWAY",
                "items", new Object[]{Map.of("productId", product, "quantity", 2)});
        Reply first = send(post("/api/orders"), admin, order);
        Reply second = send(post("/api/orders"), admin, order);
        assertThat(first.status()).isEqualTo(201);
        assertThat(second.text("orderNumber")).isEqualTo(first.text("orderNumber"));
        assertThat(first.body().get("total").asDouble()).isEqualTo(25.0);
    }

    @Test
    void statusAdvancesOneStepAndCancelNeedsPermission() throws Exception {
        String waiter = employee("WAITER");
        String id = takeAway(waiter, newProduct(10), 1).text("id");
        assertThat(send(post("/api/orders/" + id + "/status"), waiter, Map.of("status", "SERVED")).status())
                .isEqualTo(409);
        assertThat(send(post("/api/orders/" + id + "/status"), waiter, Map.of("status", "PREPARING")).status())
                .isEqualTo(200);
        assertThat(send(post("/api/orders/" + id + "/cancel"), waiter, Map.of("reason", "x")).status())
                .isEqualTo(403);
        assertThat(send(post("/api/orders/" + id + "/cancel"), admin(), Map.of("reason", "erreur")).status())
                .isEqualTo(200);
    }

    @Test
    void transferAndMergeFreeTheSourceTable() throws Exception {
        String admin = admin();
        String product = newProduct(10);
        String t1 = newTable();
        String t2 = newTable();
        Object[] items = {Map.of("productId", product, "quantity", 1)};
        String a = send(post("/api/orders"), admin,
                Map.of("orderType", "DINE_IN", "tableId", t1, "items", items)).text("id");
        String b = send(post("/api/orders"), admin,
                Map.of("orderType", "DINE_IN", "tableId", t2, "items", items)).text("id");
        Reply merged = send(post("/api/orders/" + a + "/merge"), admin, Map.of("sourceOrderId", b));
        assertThat(merged.body().get("total").asDouble()).isEqualTo(20.0);
        fetch("/api/tables", admin).body().forEach(t -> {
            if (t.get("id").asText().equals(t2)) {
                assertThat(t.get("status").asText()).isEqualTo("AVAILABLE");
            }
        });
    }
}
