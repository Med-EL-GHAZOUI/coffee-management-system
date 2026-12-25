package com.cafe.notifications;

import com.cafe.security.CurrentUser;
import com.cafe.users.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final JdbcTemplate jdbc;
    private final CurrentUser currentUser;

    @GetMapping
    List<Map<String, Object>> list() {
        User user = currentUser.get();
        return jdbc.queryForList("select n.id, n.type, n.message, n.created_at as \"createdAt\", "
                        + "r.user_id is not null as read from notifications n "
                        + "left join notification_reads r on r.notification_id = n.id and r.user_id = ? "
                        + "where n.permission = any (string_to_array(?, ',')) order by n.created_at desc limit 100",
                user.getId(), String.join(",", user.permissionNames()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@PathVariable UUID id) {
        jdbc.update("insert into notification_reads(notification_id, user_id) "
                + "select id, ? from notifications where id = ? on conflict do nothing", currentUser.id(), id);
    }
}
