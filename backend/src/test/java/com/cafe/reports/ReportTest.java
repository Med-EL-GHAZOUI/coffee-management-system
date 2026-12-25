package com.cafe.reports;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ReportTest extends IntegrationTest {

    @Test
    void dashboardAndExportsRespondForManagerOnly() throws Exception {
        String manager = employee("MANAGER");
        assertThat(fetch("/api/reports/dashboard", manager).status()).isEqualTo(200);
        assertThat(fetch("/api/reports/dashboard", employee("CASHIER")).status()).isEqualTo(403);
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Casablanca"));
        String range = "?from=" + today.minusDays(7) + "&to=" + today;
        assertThat(fetch("/api/reports/export.pdf" + range, manager).status()).isEqualTo(200);
        assertThat(fetch("/api/reports/export.xlsx" + range, manager).status()).isEqualTo(200);
    }
}
