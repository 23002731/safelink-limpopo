package com.safelink.safelink_limpopo.dto;

import java.time.LocalDateTime;

/**
 * A "please confirm" request, as a moderator sees it. It says which case it is about
 * (caseType "INCIDENT" or "MISSING_PERSON" and caseId) but not who sent it.
 */
public record RequestSummary(Long id, String caseType, Long caseId, String title, LocalDateTime requestedAt) {
}
