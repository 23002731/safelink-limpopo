package com.safelink.safelink_limpopo.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * One row of the audit trail: WHO did WHAT to WHICH item and WHEN.
 *
 * It never holds passwords, tokens or contact details, only a short description (see AuditService).
 * The user is stored as an id plus the username at that time, so the row stays readable
 * even if the account is changed later. The action is plain text (the name of AuditAction).
 */
@Entity
@Table(name = "audit_log")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The user who did it (null if nobody was logged in)
    private Long userId;
    private String username;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(nullable = false, length = 30)
    private String entityType;   // "INCIDENT", "MISSING_PERSON", "USER" or "SOS"

    private Long entityId;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(length = 300)
    private String details;

    public Long getId() { return id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }

    public Long getEntityId() { return entityId; }
    public void setEntityId(Long entityId) { this.entityId = entityId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
}
