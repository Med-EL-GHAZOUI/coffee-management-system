package com.cafe.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, String> {
    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.userId = :userId")
    void revokeAll(UUID userId);

    /** Retourne 1 pour un seul appelant : un jeton ne peut être échangé qu'une fois. */
    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.tokenHash = :hash and t.revoked = false")
    int consume(String hash);
}
