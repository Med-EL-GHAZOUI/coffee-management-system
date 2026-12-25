package com.cafe.auth;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import com.cafe.system.AppSettings;
import com.cafe.system.Maintenance;
import jakarta.servlet.http.HttpServletRequest;
import com.cafe.users.User;
import com.cafe.users.UserDto;
import com.cafe.users.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final AuditService audit;
    private final AppSettings settings;
    private final HttpServletRequest request;
    private final SecureRandom random = new SecureRandom();

    @Value("${cafe.security.access-token-minutes}")
    private long accessMinutes;
    @Value("${cafe.security.refresh-token-days}")
    private long refreshDays;

    public record Tokens(String accessToken, String refreshToken, long expiresInSeconds, UserDto user) {
    }

    // noRollbackFor : le compteur d'échecs et le journal doivent être conservés.
    @Transactional(noRollbackFor = ApiException.class)
    public Tokens login(String username, String password) {
        User user = users.findByUsernameIgnoreCase(username.trim()).orElse(null);
        if (user != null && user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            throw ApiException.unauthorized("Compte verrouillé, réessayez plus tard");
        }
        if (user == null || !user.isActive() || !passwords.matches(password, user.getPasswordHash())) {
            if (user != null) {
                user.setFailedLogins(user.getFailedLogins() + 1);
                if (user.getFailedLogins() >= MAX_FAILURES) {
                    user.setFailedLogins(0);
                    user.setLockedUntil(Instant.now().plus(LOCK));
                }
            }
            audit.log(user, "LOGIN_FAILED", username);
            throw ApiException.unauthorized("Identifiants invalides");
        }
        user.setFailedLogins(0);
        user.setLockedUntil(null);
        checkMaintenance(user);
        audit.log(user, "LOGIN", null);
        return issue(user);
    }

    @Transactional
    public Tokens refresh(String token) {
        String hash = hash(token);
        RefreshToken stored = refreshTokens.findById(hash)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> ApiException.unauthorized("Session expirée"));
        // Vérifié avant de consommer le jeton : la session reprend après la maintenance.
        users.findById(stored.getUserId()).ifPresent(this::checkMaintenance);
        if (refreshTokens.consume(hash) != 1) {
            throw ApiException.unauthorized("Session expirée");
        }
        User user = users.findById(stored.getUserId()).filter(User::isActive)
                .orElseThrow(() -> ApiException.unauthorized("Session expirée"));
        return issue(user);
    }

    @Transactional
    public void logout(User user) {
        refreshTokens.revokeAll(user.getId());
        audit.log(user, "LOGOUT", null);
    }

    @Transactional
    public void changePassword(User user, String current, String next) {
        if (!passwords.matches(current, user.getPasswordHash())) {
            throw ApiException.badRequest("Mot de passe actuel incorrect");
        }
        user.setPasswordHash(passwords.encode(next));
        users.save(user);
        refreshTokens.revokeAll(user.getId());
        audit.log(user, "PASSWORD_CHANGE", null);
    }

    private void checkMaintenance(User user) {
        if (settings.maintenance() && !user.permissionNames().contains(AppSettings.SYSTEM)) {
            throw Maintenance.inProgress();
        }
    }

    private Tokens issue(User user) {
        Instant now = Instant.now();
        Duration ttl = Duration.ofMinutes(accessMinutes);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .claim("ep", user.getSessionEpoch())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        String access = jwt.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken stored = new RefreshToken();
        stored.setTokenHash(hash(refresh));
        stored.setUserId(user.getId());
        stored.setExpiresAt(now.plus(Duration.ofDays(refreshDays)));
        String agent = request.getHeader("User-Agent");
        stored.setUserAgent(agent == null ? null : agent.substring(0, Math.min(agent.length(), 200)));
        refreshTokens.save(stored);
        return new Tokens(access, refresh, ttl.toSeconds(), UserDto.from(user, settings.permissions(user)));
    }

    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
