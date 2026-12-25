package com.cafe.sync;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class SyncTest extends IntegrationTest {

    @Test
    void replayedBatchIsAppliedOnceAndPermissionsStillApply() throws Exception {
        String waiter = employee("WAITER");
        UUID order = UUID.randomUUID();
        String product = newProduct(15);
        Map<String, Object> batch = Map.of("deviceId", UUID.randomUUID(), "operations", List.of(
                Map.of("operationId", UUID.randomUUID(), "type", "CREATE_ORDER", "payload",
                        Map.of("id", order, "orderType", "TAKE_AWAY",
                                "items", List.of(Map.of("productId", product, "quantity", 1)))),
                Map.of("operationId", UUID.randomUUID(), "type", "PAY", "orderId", order, "payload",
                        Map.of("amount", 15, "method", "CARD", "idempotencyKey", order.toString()))));

        Reply first = send(post("/api/sync"), waiter, batch);
        assertThat(first.body().get(0).get("outcome").asText()).isEqualTo("APPLIED");
        assertThat(first.body().get(1).get("outcome").asText()).isEqualTo("REJECTED");

        Reply second = send(post("/api/sync"), waiter, batch);
        assertThat(second.body().get(0).get("outcome").asText()).isEqualTo("DUPLICATE");
        assertThat(fetch("/api/orders/" + order, waiter).text("paymentStatus")).isEqualTo("UNPAID");
    }
}
