package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.entity.AuditAction;
import com.safelink.safelink_limpopo.entity.AuditLog;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.AuditLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * Writes and reads the audit trail.
 *
 * RULE for whoever calls log(): the "details" text must be short and must NEVER contain a password,
 * a token or full contact details (email address, phone number, coordinates). Use ids, counts and
 * status names. Details longer than 300 characters are cut off here as a safety net.
 */
@Service
public class AuditService {

    public static final int MAX_DETAILS = 300;

    @Autowired
    private AuditLogRepository auditLogRepository;

    /** Writes one row. actor may be null (then no user is recorded). */
    public void log(User actor, AuditAction action, String entityType, Long entityId, String details) {
        AuditLog row = new AuditLog();
        if (actor != null) {
            row.setUserId(actor.getId());
            row.setUsername(actor.getUsername());
        }
        row.setAction(action.name());
        row.setEntityType(entityType);
        row.setEntityId(entityId);
        row.setDetails(shorten(details, MAX_DETAILS));
        auditLogRepository.save(row);
    }

    /** The latest 100 entries, newest first. If action is given, only that kind of action. */
    public List<AuditLog> latest(String action) {
        if (action == null || action.isBlank()) {
            return auditLogRepository.findTop100ByOrderByCreatedAtDescIdDesc();
        }
        return auditLogRepository.findTop100ByActionOrderByCreatedAtDescIdDesc(action.trim());
    }

    /** The names of all actions (for the filter drop-down). */
    public List<String> actionNames() {
        return Arrays.stream(AuditAction.values()).map(Enum::name).toList();
    }

    /** Cuts a text to at most max characters (used for notes and reasons inside the details). */
    public static String shorten(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max - 3) + "...";
    }
}
