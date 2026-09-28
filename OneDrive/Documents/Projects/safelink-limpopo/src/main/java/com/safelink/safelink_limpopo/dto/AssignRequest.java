package com.safelink.safelink_limpopo.dto;

/** The id of the moderator to assign an incident to. null = remove the assignment. */
public record AssignRequest(Long moderatorId) {
}
