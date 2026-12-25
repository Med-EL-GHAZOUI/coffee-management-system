package com.cafe.audit;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findByActionInOrderByCreatedAtDesc(Collection<String> actions, Pageable page);

    List<AuditLog> findAllByOrderByCreatedAtDesc(Pageable page);
}
