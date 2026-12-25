package com.cafe.payments;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CashSessionRepository extends JpaRepository<CashSession, UUID> {
    /** Verrou partagé entre encaissements et clôture : aucun paiement ne tombe après le calcul. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from CashSession s where s.closedAt is null")
    Optional<CashSession> lockOpen();

    Optional<CashSession> findByClosedAtIsNull();

    List<CashSession> findTop60ByOrderByOpenedAtDesc();
}
