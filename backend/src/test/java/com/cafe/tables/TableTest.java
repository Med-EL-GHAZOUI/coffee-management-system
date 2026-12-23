package com.cafe.tables;

import com.cafe.IntegrationTest;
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
}
