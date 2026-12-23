package com.cafe.security;

import com.cafe.common.ApiException;
import com.cafe.users.User;
import com.cafe.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CurrentUser {
    private final UserRepository users;

    public Optional<User> optional() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
            return users.findById(UUID.fromString(token.getName()));
        }
        return Optional.empty();
    }

    public User get() {
        return optional().orElseThrow(() -> ApiException.unauthorized("Non authentifié"));
    }

    public UUID id() {
        return get().getId();
    }

    public boolean has(String permission) {
        return get().permissionNames().contains(permission);
    }
}
