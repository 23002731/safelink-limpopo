package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;

import java.time.LocalDateTime;

/** One row of the administrator's user list. No password and no email address. */
public record AdminUserResponse(Long id, String username, Role role, boolean active, boolean emailVerified,
                                LocalDateTime dateRegistered) {

    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(user.getId(), user.getUsername(), user.getRole(), user.isActive(),
                user.isEmailVerified(), user.getDateRegistered());
    }
}
