package com.cafe.auth;

import com.cafe.users.RoleRepository;
import com.cafe.users.User;
import com.cafe.users.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

/**
 * Crée au démarrage les comptes « admin » (base vide) et « superadmin » (si CAFE_SUPERADMIN_PASSWORD est défini),
 * sans mot de passe par défaut dans le code.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;

    @Value("${cafe.admin-password}")
    private String configured;

    @Value("${cafe.super-admin-password}")
    private String superAdminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createAdmin();
        createSuperAdmin();
    }

    private void createAdmin() {
        if (users.count() > 0) {
            return;
        }
        String password = configured;
        if (password.isBlank()) {
            byte[] bytes = new byte[12];
            new SecureRandom().nextBytes(bytes);
            password = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            log.warn("Compte admin créé, mot de passe initial (à changer) : {}", password);
        }
        create("admin", "Administrateur", password, "ADMIN");
    }

    /** Fonctionne aussi sur une base existante ; un compte déjà créé n'est jamais réécrit. */
    private void createSuperAdmin() {
        if (superAdminPassword.isBlank() || users.findByUsernameIgnoreCase("superadmin").isPresent()) {
            return;
        }
        if (superAdminPassword.length() < 12) {
            log.warn("Compte superadmin non créé : CAFE_SUPERADMIN_PASSWORD doit faire 12 caractères minimum");
            return;
        }
        create("superadmin", "Super administrateur", superAdminPassword, "SUPER_ADMIN");
    }

    private void create(String username, String fullName, String password, String role) {
        User user = new User();
        user.setFullName(fullName);
        user.setUsername(username);
        user.setPasswordHash(passwords.encode(password));
        user.getRoles().addAll(roles.findByNameIn(List.of(role)));
        users.save(user);
    }
}
