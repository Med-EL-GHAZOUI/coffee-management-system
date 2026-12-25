package com.cafe.users;

import com.cafe.audit.AuditService;
import com.cafe.auth.RefreshTokenRepository;
import com.cafe.common.ApiException;
import com.cafe.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasAuthority('USER_MANAGE')")
@RequiredArgsConstructor
public class UserController {
    private static final String SUPER_ADMIN = "SUPER_ADMIN";

    private final UserRepository users;
    private final RoleRepository roles;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwords;
    private final AuditService audit;
    private final CurrentUser currentUser;

    public record CreateUser(@NotBlank String fullName, @NotBlank String username,
                             @NotBlank @Size(min = 8, max = 72) String password,
                             @NotEmpty Set<String> roles) {
    }

    public record UpdateUser(@NotBlank String fullName, boolean active, @NotEmpty Set<String> roles,
                             @Size(min = 8, max = 72) String newPassword) {
    }

    @GetMapping
    List<UserDto> list() {
        // Le compte super admin (maintenance) n'apparaît dans aucune liste.
        return users.findAll().stream()
                .filter(user -> !user.isDeleted() && !user.roleNames().contains(SUPER_ADMIN))
                .map(UserDto::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    UserDto create(@Valid @RequestBody CreateUser request) {
        if (users.findByUsernameIgnoreCase(request.username()).isPresent()) {
            throw ApiException.conflict("Nom d'utilisateur déjà pris");
        }
        if (request.roles().contains(SUPER_ADMIN)) {
            throw ApiException.forbidden("Il n'existe qu'un seul compte super administrateur");
        }
        User user = new User();
        user.setFullName(request.fullName());
        user.setUsername(request.username().trim());
        user.setPasswordHash(passwords.encode(request.password()));
        user.setRoles(resolve(request.roles()));
        users.save(user);
        audit.log("USER_CREATE", user.getUsername());
        return UserDto.from(user);
    }

    @PutMapping("/{id}")
    @Transactional
    UserDto update(@PathVariable UUID id, @Valid @RequestBody UpdateUser request) {
        User user = find(id);
        protectSuperAdmin(user.roleNames());
        protectSuperAdmin(request.roles());
        if (request.roles().contains(SUPER_ADMIN) && !user.roleNames().contains(SUPER_ADMIN)) {
            throw ApiException.forbidden("Il n'existe qu'un seul compte super administrateur");
        }
        String ownRole = user.roleNames().contains(SUPER_ADMIN) ? SUPER_ADMIN : "ADMIN";
        if (id.equals(currentUser.id()) && (!request.active() || !request.roles().contains(ownRole))) {
            throw ApiException.badRequest("Impossible de retirer vos propres droits administrateur");
        }
        user.setFullName(request.fullName());
        user.setActive(request.active());
        user.setRoles(resolve(request.roles()));
        if (request.newPassword() != null) {
            user.setPasswordHash(passwords.encode(request.newPassword()));
        }
        if (!request.active() || request.newPassword() != null) {
            refreshTokens.revokeAll(id);
        }
        audit.log("USER_UPDATE", user.getUsername() + " " + user.roleNames());
        return UserDto.from(user);
    }

    /** L'historique de l'employé est conservé ; son identifiant redevient disponible. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void delete(@PathVariable UUID id) {
        User user = find(id);
        if (user.roleNames().contains("ADMIN") || user.roleNames().contains(SUPER_ADMIN)) {
            throw ApiException.forbidden("Un compte administrateur ne peut pas être supprimé");
        }
        audit.log("USER_DELETE", user.getUsername());
        user.setDeleted(true);
        user.setActive(false);
        user.setDeletedUsername(user.getUsername());
        user.setUsername("supprime-" + id);
        refreshTokens.revokeAll(id);
    }

    private User find(UUID id) {
        return users.findById(id).filter(user -> !user.isDeleted())
                .orElseThrow(() -> ApiException.notFound("Utilisateur"));
    }

    /** Seul un super admin peut modifier ou désactiver le compte super admin. */
    private void protectSuperAdmin(Set<String> roleNames) {
        if (roleNames.contains(SUPER_ADMIN) && !currentUser.get().roleNames().contains(SUPER_ADMIN)) {
            throw ApiException.forbidden("Réservé au super administrateur");
        }
    }

    private Set<Role> resolve(Set<String> names) {
        List<Role> found = roles.findByNameIn(names);
        if (found.size() != names.size()) {
            throw ApiException.badRequest("Rôle inconnu");
        }
        return new HashSet<>(found);
    }
}
