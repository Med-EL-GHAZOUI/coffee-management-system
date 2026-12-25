package com.cafe.auth;

import com.cafe.IntegrationTest;
import com.cafe.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

class AuthTest extends IntegrationTest {

    @Autowired
    private UserRepository users;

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
    void onlySuperAdminManagesSuperAdmins() throws Exception {
        String superAdmin = login("superadmin");
        String id = users.findByUsernameIgnoreCase("superadmin").orElseThrow().getId().toString();
        assertThat(fetch("/api/users", admin()).body().toString()).doesNotContain(id);
        assertThat(fetch("/api/users", superAdmin).body().toString()).doesNotContain(id);
        Map<String, Object> disable = Map.of("fullName", "X", "active", false, "roles", new String[]{"WAITER"});
        assertThat(send(put("/api/users/" + id), admin(), disable).status()).isEqualTo(403);
        assertThat(send(post("/api/users"), admin(), Map.of("fullName", "X", "username", "x-" + System.nanoTime(),
                "password", TEST_PASSWORD, "roles", new String[]{"SUPER_ADMIN"})).status()).isEqualTo(403);
        assertThat(send(put("/api/users/" + id), superAdmin, disable).status()).isEqualTo(400);
        assertThat(send(delete("/api/users/" + id), admin(), null).status()).isEqualTo(403);
        assertThat(send(post("/api/users"), superAdmin, Map.of("fullName", "X", "username", "y-" + System.nanoTime(),
                "password", TEST_PASSWORD, "roles", new String[]{"SUPER_ADMIN"})).status()).isEqualTo(403);
        for (var user : fetch("/api/users", superAdmin).body()) {
            if (user.get("username").asText().equals("admin")) {
                assertThat(send(delete("/api/users/" + user.get("id").asText()), superAdmin, null).status())
                        .isEqualTo(403);
            }
        }
        assertThat(fetch("/api/audit", superAdmin).body().toString()).contains("superadmin");
        assertThat(fetch("/api/audit", admin()).body().toString()).doesNotContain("superadmin");
        assertThat(fetch("/api/audit/logins", admin()).body().toString()).doesNotContain("superadmin");
    }

    @Test
    void deletedEmployeeDisappearsAndCannotLogIn() throws Exception {
        String username = "gone-" + System.nanoTime();
        Map<String, Object> employee = Map.of("fullName", "Gone", "username", username,
                "password", TEST_PASSWORD, "roles", new String[]{"WAITER"});
        String id = send(post("/api/users"), admin(), employee).text("id");
        String token = login(username);

        assertThat(send(delete("/api/users/" + id), employee("MANAGER"), null).status()).isEqualTo(403);
        assertThat(send(delete("/api/users/" + id), admin(), null).status()).isEqualTo(204);

        assertThat(fetch("/api/users", admin()).body().toString()).doesNotContain(id);
        assertThat(fetch("/api/orders", token).status()).isEqualTo(401);
        assertThat(send(post("/api/auth/login"), null,
                Map.of("username", username, "password", TEST_PASSWORD)).status()).isEqualTo(401);
        assertThat(send(post("/api/users"), admin(), employee).status()).isEqualTo(201);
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
