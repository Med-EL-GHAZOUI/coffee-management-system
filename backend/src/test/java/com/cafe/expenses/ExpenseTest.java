package com.cafe.expenses;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class ExpenseTest extends IntegrationTest {

    @Test
    void cashExpenseLowersExpectedDrawer() throws Exception {
        String manager = employee("MANAGER");
        send(post("/api/cash/open"), manager, Map.of("amount", 200));
        double before = fetch("/api/cash/current", manager).body().get("expectedAmount").asDouble();
        send(post("/api/expenses"), manager, Map.of("category", "Divers", "description", "Glaçons",
                "amount", 30, "paidFromCash", true));
        assertThat(fetch("/api/cash/current", manager).body().get("expectedAmount").asDouble())
                .isEqualTo(before - 30);
        send(post("/api/cash/close"), manager, Map.of("amount", before - 30));
    }
}
