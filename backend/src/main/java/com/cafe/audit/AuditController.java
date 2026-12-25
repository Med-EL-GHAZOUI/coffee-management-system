package com.cafe.audit;

import com.cafe.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasAuthority('USER_MANAGE')")
@RequiredArgsConstructor
public class AuditController {
    private final AuditLogRepository logs;
    private final CurrentUser currentUser;

    @GetMapping
    List<AuditLog> recent(@RequestParam(defaultValue = "0") int page) {
        return visible(logs.findAllByOrderByCreatedAtDesc(PageRequest.of(page, 100)));
    }

    @GetMapping("/logins")
    List<AuditLog> logins(@RequestParam(defaultValue = "0") int page) {
        return visible(logs.findByActionInOrderByCreatedAtDesc(List.of("LOGIN", "LOGIN_FAILED", "LOGOUT"),
                PageRequest.of(page, 100)));
    }

    /** Les traces du compte super admin ne sont montrées qu'à lui. */
    private List<AuditLog> visible(List<AuditLog> entries) {
        if (currentUser.get().roleNames().contains("SUPER_ADMIN")) {
            return entries;
        }
        return entries.stream().filter(entry -> !mentionsSuperAdmin(entry)).toList();
    }

    private static boolean mentionsSuperAdmin(AuditLog entry) {
        return "superadmin".equalsIgnoreCase(entry.getUsername())
                || String.valueOf(entry.getDetails()).toLowerCase(Locale.ROOT).contains("superadmin");
    }
}
