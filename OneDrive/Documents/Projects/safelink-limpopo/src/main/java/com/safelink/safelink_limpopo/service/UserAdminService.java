package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.entity.AuditAction;
import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * What an administrator can do to users: change a role, switch an account off or on.
 * Who may call this (ADMIN only) is decided in AdminController; the safety rules are here:
 *   1. There must always be at least one active administrator (the last one cannot be demoted or deactivated).
 *   2. An administrator cannot change their own role or deactivate their own account.
 * Every change is written to the audit log.
 */
@Service
public class UserAdminService {

    public static final String USER = "USER";

    @Autowired private UserRepository userRepository;
    @Autowired private AuditService auditService;

    @Transactional(readOnly = true)
    public List<User> allUsers() {
        return userRepository.findAllByOrderByUsernameAsc();
    }

    /** Promotes or demotes a user. */
    @Transactional
    public User changeRole(Long targetId, Role newRole, User actor) {
        User target = find(targetId);
        Role oldRole = target.getRole();
        if (oldRole == newRole) {
            return target;   // nothing to do
        }

        // Rule 1 first: taking the admin role away from the last active administrator is never allowed
        if (oldRole == Role.ADMIN && target.isActive() && isLastActiveAdmin()) {
            throw lastAdmin();
        }
        // Rule 2
        if (target.getId().equals(actor.getId())) {
            throw bad("You cannot change your own role. Ask another administrator.");
        }

        target.setRole(newRole);
        userRepository.save(target);
        auditService.log(actor, AuditAction.ROLE_CHANGED, USER, target.getId(),
                target.getUsername() + ": " + oldRole + " -> " + newRole);
        return target;
    }

    /** Switches an account off (active = false) or on again (active = true). */
    @Transactional
    public User setActive(Long targetId, boolean active, User actor) {
        User target = find(targetId);
        if (target.isActive() == active) {
            return target;   // nothing to do
        }

        if (!active) {
            // Rule 1: the last active administrator cannot be switched off
            if (target.getRole() == Role.ADMIN && isLastActiveAdmin()) {
                throw lastAdmin();
            }
            // Rule 2
            if (target.getId().equals(actor.getId())) {
                throw bad("You cannot deactivate your own account. Ask another administrator.");
            }
        }

        target.setActive(active);
        userRepository.save(target);
        auditService.log(actor, active ? AuditAction.USER_REACTIVATED : AuditAction.USER_DEACTIVATED,
                USER, target.getId(), target.getUsername());
        return target;
    }

    // True when only one administrator can still log in
    private boolean isLastActiveAdmin() {
        return userRepository.countByRoleAndActiveTrue(Role.ADMIN) <= 1;
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private ResponseStatusException lastAdmin() {
        return bad("There must always be at least one active administrator.");
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
