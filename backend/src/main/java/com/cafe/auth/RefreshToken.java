package com.cafe.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
@Getter
@Setter
public class RefreshToken {
    @Id
    private String tokenHash;
    private UUID userId;
    private Instant expiresAt;
    private boolean revoked;
    private String userAgent;
    private Instant createdAt = Instant.now();
}
