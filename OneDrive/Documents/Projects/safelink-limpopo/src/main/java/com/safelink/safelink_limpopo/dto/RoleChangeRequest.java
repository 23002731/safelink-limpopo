package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.Role;
import jakarta.validation.constraints.NotNull;

/** The new role for a user: COMMUNITY_MEMBER, MODERATOR or ADMIN. */
public record RoleChangeRequest(@NotNull(message = "Role is required") Role role) {
}
