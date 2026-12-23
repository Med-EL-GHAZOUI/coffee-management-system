package com.cafe.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasAuthority('USER_MANAGE')")
@RequiredArgsConstructor
public class AuditController {
    private final AuditLogRepository logs;

    @GetMapping
    List<AuditLog> recent(@RequestParam(defaultValue = "0") int page) {
        return logs.findAllByOrderByCreatedAtDesc(PageRequest.of(page, 100));
    }

    @GetMapping("/logins")
    List<AuditLog> logins(@RequestParam(defaultValue = "0") int page) {
        return logs.findByActionInOrderByCreatedAtDesc(List.of("LOGIN", "LOGIN_FAILED", "LOGOUT"),
                PageRequest.of(page, 100));
    }
}
