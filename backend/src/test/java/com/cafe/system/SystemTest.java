package com.cafe.system;

import com.cafe.IntegrationTest;
import com.cafe.users.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class SystemTest extends IntegrationTest {
    @Autowired
    private UserRepository users;

    private String superAdmin() throws Exception {
        return login("superadmin");
    }

    private String idOf(String username) {
        return users.findByUsernameIgnoreCase(username).orElseThrow().getId().toString();
    }

    private String usernameOf(String token) throws Exception {
        return fetch("/api/auth/me", token).text("username");
    }

    @Test
    void onlyTheSuperAdminUsesSystemTools() throws Exception {
        for (String url : List.of("/api/system/audit", "/api/system/status", "/api/system/accounts",
                "/api/system/backups", "/api/system/roles", "/api/system/payments", "/api/system/export.zip",
                "/api/system/deleted-users")) {
            assertThat(fetch(url, admin()).status()).as(url).isEqualTo(403);
        }
        String superAdmin = superAdmin();
        assertThat(fetch("/api/system/status", superAdmin).text("database")).startsWith("PostgreSQL");
        assertThat(fetch("/api/system/audit?user=superadmin", superAdmin).body()).isNotEmpty();
        assertThat(send(get("/api/system/export.zip"), superAdmin, null).status()).isEqualTo(200);
        assertThat(send(post("/api/system/reset"), superAdmin, Map.of("confirm", "oui")).status()).isEqualTo(400);
        assertThat(fetch("/api/system/backups/..%2F..%2Fpom.xml", superAdmin).status()).isIn(400, 404);
    }

    @Test
    void disconnectingAndResettingAPasswordClosesSessionsAtOnce() throws Exception {
        String waiter = employee("WAITER");
        String username = usernameOf(waiter);
        String superAdmin = superAdmin();
        assertThat(send(post("/api/system/accounts/" + idOf(username) + "/disconnect"), superAdmin, null).status())
                .isEqualTo(204);
        assertThat(fetch("/api/auth/me", waiter).status()).isEqualTo(401);

        String again = login(username);
        assertThat(send(post("/api/system/accounts/" + idOf(username) + "/password"), superAdmin,
                Map.of("newPassword", "another-password")).status()).isEqualTo(204);
        assertThat(fetch("/api/auth/me", again).status()).isEqualTo(401);
        assertThat(send(post("/api/auth/login"), null,
                Map.of("username", username, "password", "another-password")).status()).isEqualTo(200);
    }

    @Test
    void deletedEmployeesComeBack() throws Exception {
        String username = usernameOf(employee("WAITER"));
        String id = idOf(username);
        String superAdmin = superAdmin();
        send(delete("/api/users/" + id), admin(), null);
        assertThat(fetch("/api/system/deleted-users", superAdmin).body().toString()).contains(username);
        assertThat(send(post("/api/system/deleted-users/" + id + "/restore"), superAdmin,
                Map.of("username", username, "password", TEST_PASSWORD)).status()).isEqualTo(204);
        login(username);
        assertThat(idOf(username)).isEqualTo(id);
    }

    @Test
    void rolesModulesAndMaintenanceApplyImmediately() throws Exception {
        String superAdmin = superAdmin();
        String manager = employee("MANAGER");
        assertThat(fetch("/api/expenses", manager).status()).isEqualTo(200);
        Map<String, Object> normal = settings(true, false);
        try {
            assertThat(send(put("/api/system/settings"), superAdmin, settings(false, false)).status()).isEqualTo(200);
            assertThat(fetch("/api/expenses", manager).status()).isEqualTo(403);
            assertThat(fetch("/api/auth/me", manager).body().toString()).doesNotContain("EXPENSE_MANAGE");
            assertThat(fetch("/api/expenses", superAdmin).status()).isEqualTo(200);

            send(put("/api/system/settings"), superAdmin, settings(true, true));
            assertThat(fetch("/api/expenses", manager).status()).isEqualTo(503);
            assertThat(send(post("/api/auth/login"), null,
                    Map.of("username", "admin", "password", TEST_PASSWORD)).status()).isEqualTo(503);
            assertThat(fetch("/api/expenses", superAdmin).status()).isEqualTo(200);
        } finally {
            send(put("/api/system/settings"), superAdmin, normal);
        }

        var before = fetch("/api/system/roles", superAdmin).body().get("roles").get(1);
        assertThat(before.get("name").asText()).isEqualTo("MANAGER");
        try {
            assertThat(send(put("/api/system/roles/MANAGER"), superAdmin,
                    Map.of("permissions", List.of("REPORT_VIEW"))).status()).isEqualTo(204);
            assertThat(fetch("/api/expenses", manager).status()).isEqualTo(403);
            assertThat(send(put("/api/system/roles/MANAGER"), superAdmin,
                    Map.of("permissions", List.of("SYSTEM_MANAGE"))).status()).isEqualTo(400);
            assertThat(send(put("/api/system/roles/SUPER_ADMIN"), superAdmin,
                    Map.of("permissions", List.of())).status()).isEqualTo(403);
        } finally {
            send(put("/api/system/roles/MANAGER"), superAdmin, Map.of("permissions", before.get("permissions")));
        }
    }

    @Test
    void aCancelledPaymentStaysRecordedAndTheOrderIsDueAgain() throws Exception {
        String superAdmin = superAdmin();
        String admin = admin();
        if (fetch("/api/cash/current", admin).body().get("session").isNull()) {
            send(post("/api/cash/open"), admin, Map.of("amount", 100));
        }
        String order = takeAway(admin, newProduct(20), 1).text("id");
        String payment = send(post("/api/orders/" + order + "/payments"), admin,
                Map.of("amount", 20, "method", "CASH", "idempotencyKey", "sys-" + order)).text("id");
        String session = fetch("/api/cash/current", admin).body().get("session").get("id").asText();
        send(post("/api/cash/close"), admin, Map.of("amount", 0));
        var reason = Map.of("reason", "erreur de saisie");

        assertThat(send(post("/api/system/payments/" + payment + "/cancel"), superAdmin, reason).status())
                .isEqualTo(409);
        assertThat(send(post("/api/system/cash-sessions/" + session + "/reopen"), superAdmin, reason).status())
                .isEqualTo(204);
        assertThat(send(post("/api/system/payments/" + payment + "/cancel"), superAdmin, reason).status())
                .isEqualTo(204);
        assertThat(send(post("/api/system/payments/" + payment + "/cancel"), superAdmin, reason).status())
                .isEqualTo(409);
        assertThat(fetch("/api/orders/" + order, admin).text("paymentStatus")).isEqualTo("UNPAID");
        assertThat(fetch("/api/orders/" + order + "/payments", admin).body().get(0).get("status").asText())
                .isEqualTo("CANCELLED");
        assertThat(send(post("/api/orders/" + order + "/payments"), admin,
                Map.of("amount", 20, "method", "CASH", "idempotencyKey", "again-" + order)).status()).isEqualTo(201);
        send(post("/api/cash/close"), admin, Map.of("amount", 0));
    }

    @Test
    void exportedTextIsNeverAFormula() {
        assertThat(DataController.cell("=1+1")).isEqualTo("\"'=1+1\"");
        assertThat(DataController.cell(new java.math.BigDecimal("-2.50"))).isEqualTo("\"-2.50\"");
    }

    private static Map<String, Object> settings(boolean expenses, boolean maintenance) {
        return Map.of("name", "Dos Olivos", "address", "", "phone", "", "footer", "Merci de votre visite",
                "modules", Map.of("stock", true, "suppliers", true, "expenses", expenses),
                "maintenance", maintenance);
    }
}
