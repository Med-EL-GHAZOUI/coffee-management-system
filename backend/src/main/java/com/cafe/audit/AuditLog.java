package com.cafe.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
@Getter
@Setter
public class AuditLog {
    @Id
    @GeneratedValue
    private UUID id;
    private UUID userId;
    private String username;
    private String action;
    private String details;
    private Instant createdAt = Instant.now();
}
