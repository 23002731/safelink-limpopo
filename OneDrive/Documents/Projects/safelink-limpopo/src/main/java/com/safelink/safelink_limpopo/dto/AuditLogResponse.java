package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.AuditLog;

import java.time.LocalDateTime;

/** One audit trail row, for the administrator's page. */
public record AuditLogResponse(Long id, String username, String action, String entityType, Long entityId,
                               LocalDateTime createdAt, String details) {

    public static AuditLogResponse from(AuditLog row) {
        return new AuditLogResponse(row.getId(), row.getUsername(), row.getAction(), row.getEntityType(),
                row.getEntityId(), row.getCreatedAt(), row.getDetails());
    }
}
