package com.cafe.auth;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class AuthTest extends IntegrationTest {

    @Test
    void refreshTokenIsSingleUse() throws Exception {
        Reply login = send(post("/api/auth/login"), null,
                Map.of("username", "admin", "password", TEST_PASSWORD));
        Map<String, String> body = Map.of("refreshToken", login.text("refreshToken"));
        assertThat(send(post("/api/auth/refresh"), null, body).status()).isEqualTo(200);
        assertThat(send(post("/api/auth/refresh"), null, body).status()).isEqualTo(401);
    }

    @Test
    void waiterCannotManageUsers() throws Exception {
        assertThat(fetch("/api/users", employee("WAITER")).status()).isEqualTo(403);
        assertThat(fetch("/api/users", admin()).status()).isEqualTo(200);
        assertThat(fetch("/api/users", null).status()).isEqualTo(401);
    }

    @Test
    void accountLocksAfterRepeatedFailures() throws Exception {
        String username = "lock-" + System.nanoTime();
        send(post("/api/users"), admin(), Map.of("fullName", "Lock", "username", username,
                "password", TEST_PASSWORD, "roles", new String[]{"WAITER"}));
        for (int i = 0; i < 5; i++) {
            send(post("/api/auth/login"), null, Map.of("username", username, "password", "wrong-password"));
        }
        assertThat(send(post("/api/auth/login"), null,
                Map.of("username", username, "password", TEST_PASSWORD)).status()).isEqualTo(401);
    }
}
