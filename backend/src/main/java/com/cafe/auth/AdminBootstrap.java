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

/** Crée le compte « admin » au premier démarrage, sans mot de passe par défaut dans le code. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;

    @Value("${cafe.admin-password}")
    private String configured;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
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
        User admin = new User();
        admin.setFullName("Administrateur");
        admin.setUsername("admin");
        admin.setPasswordHash(passwords.encode(password));
        admin.getRoles().addAll(roles.findByNameIn(List.of("ADMIN")));
        users.save(admin);
    }
}
