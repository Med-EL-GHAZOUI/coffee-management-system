package com.cafe.tables;

import com.cafe.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class TableTest extends IntegrationTest {

    @Test
    void reserveOnceThenRelease() throws Exception {
        String admin = admin();
        String id = send(post("/api/tables"), admin,
                Map.of("tableNumber", "R" + System.nanoTime() % 100000, "capacity", 2)).text("id");
        assertThat(send(post("/api/tables/" + id + "/reserve"), admin, null).status()).isEqualTo(200);
        assertThat(send(post("/api/tables/" + id + "/reserve"), admin, null).status()).isEqualTo(409);
        assertThat(send(post("/api/tables/" + id + "/release"), admin, null).status()).isEqualTo(200);
    }

    @Test
    void paidTableStaysOccupiedUntilWaiterClearsIt() throws Exception {
        String admin = admin();
        String waiter = employee("WAITER");
        String table = newTable();
        String order = send(post("/api/orders"), waiter, Map.of("orderType", "DINE_IN", "tableId", table,
                "items", new Object[]{Map.of("productId", newProduct(10), "quantity", 1)})).text("id");
        assertThat(send(post("/api/tables/" + table + "/clear"), waiter, null).status()).isEqualTo(409);
        for (String status : new String[]{"PREPARING", "READY", "SERVED"}) {
            send(post("/api/orders/" + order + "/status"), waiter, Map.of("status", status));
        }
        assertThat(fetch("/api/notifications", admin).body().toString()).contains("à encaisser");
        assertThat(send(post("/api/orders/" + order + "/payments"), admin,
                Map.of("amount", 10, "method", "CARD", "idempotencyKey", order)).status()).isEqualTo(201);
        assertThat(row(table, admin).get("status").asText()).isEqualTo("OCCUPIED");
        assertThat(row(table, admin).get("awaitingClear").asBoolean()).isTrue();
        assertThat(send(post("/api/tables/" + table + "/clear"), waiter, null).status()).isEqualTo(200);
        assertThat(row(table, admin).get("status").asText()).isEqualTo("AVAILABLE");
    }

    private JsonNode row(String id, String token) throws Exception {
        for (JsonNode table : fetch("/api/tables", token).body()) {
            if (table.get("id").asText().equals(id)) {
                return table;
            }
        }
        throw new AssertionError("Table absente");
    }
}
