package com.cafe.notifications;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.security.authentication.TestingAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationTest extends IntegrationTest {

    @Test
    void newOrderNotifiesStaffButNotStockKeeper() throws Exception {
        String waiter = employee("WAITER");
        String number = takeAway(waiter, newProduct(10), 1).text("orderNumber");
        assertThat(fetch("/api/notifications", waiter).body().toString()).contains("#" + number);
        assertThat(fetch("/api/notifications", employee("STOCK_KEEPER")).body().toString())
                .doesNotContain("#" + number);
    }

    @Test
    void subscriptionRequiresMatchingPermission() {
        var waiter = new TestingAuthenticationToken("w", null, "ORDER_PREPARE");
        WebSocketConfig.authorize(waiter, "/topic/notifications.ORDER_PREPARE");
        assertThatThrownBy(() -> WebSocketConfig.authorize(waiter, "/topic/notifications.REPORT_VIEW"))
                .isInstanceOf(MessageDeliveryException.class);
        assertThatThrownBy(() -> WebSocketConfig.authorize(null, "/topic/orders"))
                .isInstanceOf(MessageDeliveryException.class);
    }
}
