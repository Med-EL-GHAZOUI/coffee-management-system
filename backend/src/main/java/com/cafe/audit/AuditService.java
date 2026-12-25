package com.cafe.audit;

import com.cafe.security.CurrentUser;
import com.cafe.users.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository logs;
    private final CurrentUser currentUser;

    public void log(String action, String details) {
        currentUser.optional().ifPresentOrElse(u -> log(u, action, details), () -> log(null, action, details));
    }

    public void log(User user, String action, String details) {
        AuditLog entry = new AuditLog();
        if (user != null) {
            entry.setUserId(user.getId());
            entry.setUsername(user.getUsername());
        }
        entry.setAction(action);
        entry.setDetails(details);
        logs.save(entry);
    }
}
