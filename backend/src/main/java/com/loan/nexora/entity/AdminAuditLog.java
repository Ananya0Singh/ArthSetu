package com.loan.nexora.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/** Append-only record of an ADMIN management action. Never holds secrets (passwords, tokens, OTPs). */
@Entity
@Table(name = "admin_audit_logs", indexes = {
        @Index(name = "idx_admin_audit_entity", columnList = "entityType,entityId"),
        @Index(name = "idx_admin_audit_created", columnList = "createdAt")})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AdminAuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_user_id")
    private User actor;

    @Column(nullable = false, length = 60) private String action;
    @Column(nullable = false, length = 40) private String entityType;
    private Long entityId;
    @Column(length = 1000) private String details;
    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;

    @PrePersist protected void onCreate() { createdAt = LocalDateTime.now(); }
}
