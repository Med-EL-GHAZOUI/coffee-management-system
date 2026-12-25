package com.cafe.payments;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class PaymentTest extends IntegrationTest {

    private Reply pay(String token, String order, double amount, String method, String key) throws Exception {
        return send(post("/api/orders/" + order + "/payments"), token,
                Map.of("amount", amount, "method", method, "idempotencyKey", key));
    }

    @Test
    void partialPaymentsReplayAndCashDifference() throws Exception {
        String cashier = employee("CASHIER");
        String order = takeAway(cashier, newProduct(30), 1).text("id");
        send(post("/api/cash/open"), cashier, Map.of("amount", 100));

        assertThat(pay(cashier, order, 10, "CASH", order + "-1").status()).isEqualTo(201);
        assertThat(pay(cashier, order, 10, "CASH", order + "-1").status()).isEqualTo(201);
        assertThat(fetch("/api/orders/" + order, cashier).body().get("paid").asDouble()).isEqualTo(10);
        assertThat(pay(cashier, order, 25, "CARD", order + "-2").status()).isEqualTo(400);
        pay(cashier, order, 20, "CARD", order + "-3");
        assertThat(fetch("/api/orders/" + order, cashier).text("paymentStatus")).isEqualTo("PAID");

        Reply closed = send(post("/api/cash/close"), cashier, Map.of("amount", 105));
        assertThat(closed.body().get("expectedAmount").asDouble()).isEqualTo(110);
        assertThat(closed.body().get("difference").asDouble()).isEqualTo(-5);
    }

    @Test
    void simultaneousPaymentsNeverOverpay() throws Exception {
        String admin = admin();
        String order = takeAway(admin, newProduct(50), 1).text("id");
        var tills = java.util.stream.IntStream.range(0, 4).mapToObj(i -> CompletableFuture.supplyAsync(() -> {
            try {
                return pay(admin, order, 50, "CARD", order + "-" + i).status();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        })).toList();
        assertThat(tills.stream().map(CompletableFuture::join).filter(s -> s == 201).count()).isEqualTo(1);
    }
}
