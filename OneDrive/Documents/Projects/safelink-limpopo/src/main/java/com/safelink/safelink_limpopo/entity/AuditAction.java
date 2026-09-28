package com.safelink.safelink_limpopo.entity;

/**
 * The kinds of event written to the audit log.
 * The log table stores the NAME as plain text, so adding an action here never needs a database change.
 */
public enum AuditAction {
    STATUS_CHANGED,      // an incident or missing person status changed (verify, reject, older status buttons)
    OUTCOME_SET,         // a moderator set an outcome (found safe, closed, in progress, resolved)
    ASSIGNED,            // an incident was assigned to a moderator (or unassigned)
    ROLE_CHANGED,        // an administrator changed a user's role
    USER_DEACTIVATED,    // an administrator switched an account off
    USER_REACTIVATED,    // an administrator switched an account on again
    SOS_SENT             // a user sent an SOS
}
