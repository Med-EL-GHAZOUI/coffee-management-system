package com.cafe.system;

import com.cafe.audit.AuditService;
import com.cafe.auth.RefreshTokenRepository;
import com.cafe.common.ApiException;
import com.cafe.security.CurrentUser;
import com.cafe.users.User;
import com.cafe.users.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Sécurité des comptes : appareils connectés, déblocage, mots de passe et employés supprimés. */
@RestController
@RequestMapping("/api/system")
@PreAuthorize("hasAuthority('SYSTEM_MANAGE')")
@RequiredArgsConstructor
public class AccountController {
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final CurrentUser currentUser;

    public record Account(UUID id, String fullName, String username, boolean active, boolean locked,
                          int failedLogins, List<Map<String, Object>> sessions) {
    }

    public record Password(@NotBlank @Size(min = 8, max = 72) String newPassword) {
    }

    public record Restore(@NotBlank @Size(max = 100) String username,
                          @NotBlank @Size(min = 8, max = 72) String password) {
    }

    @GetMapping("/accounts")
    @Transactional(readOnly = true)
    public List<Account> accounts() {
        return users.findAll().stream().filter(u -> !u.isDeleted()).map(u -> new Account(u.getId(), u.getFullName(),
                u.getUsername(), u.isActive(), u.getLockedUntil() != null && u.getLockedUntil().isAfter(Instant.now()),
                u.getFailedLogins(), sessions(u.getId()))).toList();
    }

    @PostMapping("/accounts/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void unlock(@PathVariable UUID id) {
        User user = find(id);
        user.setLockedUntil(null);
        user.setFailedLogins(0);
        audit.log("ACCOUNT_UNLOCK", user.getUsername());
    }

    @PostMapping("/accounts/{id}/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void disconnect(@PathVariable UUID id) {
        User user = find(id);
        if (id.equals(currentUser.id())) {
            throw ApiException.badRequest("Utilisez « Se déconnecter » pour votre propre compte");
        }
        endSessions(user);
        audit.log("ACCOUNT_DISCONNECT", user.getUsername());
    }

    @PostMapping("/accounts/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void password(@PathVariable UUID id, @Valid @RequestBody Password request) {
        User user = find(id);
        if (id.equals(currentUser.id())) {
            throw ApiException.badRequest("Changez votre mot de passe depuis Paramètres");
        }
        user.setPasswordHash(passwords.encode(request.newPassword()));
        user.setLockedUntil(null);
        user.setFailedLogins(0);
        endSessions(user);
        audit.log("PASSWORD_RESET", user.getUsername());
    }

    @GetMapping("/deleted-users")
    public List<Map<String, Object>> deleted() {
        return jdbc.queryForList("select id, full_name as \"fullName\", coalesce(deleted_username, '') as username "
                + "from users where deleted order by full_name");
    }

    @PostMapping("/deleted-users/{id}/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void restore(@PathVariable UUID id, @Valid @RequestBody Restore request) {
        User user = users.findById(id).filter(User::isDeleted)
                .orElseThrow(() -> ApiException.notFound("Utilisateur supprimé"));
        String username = request.username().trim();
        if (users.findByUsernameIgnoreCase(username).isPresent()) {
            throw ApiException.conflict("Nom d'utilisateur déjà pris");
        }
        user.setUsername(username);
        user.setPasswordHash(passwords.encode(request.password()));
        user.setDeleted(false);
        user.setDeletedUsername(null);
        user.setActive(true);
        user.setLockedUntil(null);
        user.setFailedLogins(0);
        audit.log("USER_RESTORE", username);
    }

    private void endSessions(User user) {
        user.setSessionEpoch(user.getSessionEpoch() + 1);
        refreshTokens.revokeAll(user.getId());
    }

    private List<Map<String, Object>> sessions(UUID userId) {
        List<Map<String, Object>> rows = jdbc.queryForList("select coalesce(user_agent, '') as agent, "
                + "created_at as since from refresh_tokens where user_id = ? and not revoked and expires_at > now() "
                + "order by created_at desc", userId);
        rows.forEach(row -> {
            String agent = (String) row.remove("agent");
            row.put("device", agent.startsWith("Dart") ? "Mobile"
                    : agent.startsWith("Java") ? "Desktop" : "Autre appareil");
            row.put("since", ((Timestamp) row.get("since")).toInstant());
        });
        return rows;
    }

    private User find(UUID id) {
        return users.findById(id).filter(u -> !u.isDeleted())
                .orElseThrow(() -> ApiException.notFound("Utilisateur"));
    }
}
