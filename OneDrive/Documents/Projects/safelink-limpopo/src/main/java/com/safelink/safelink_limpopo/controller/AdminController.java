package com.safelink.safelink_limpopo.controller;

import com.safelink.safelink_limpopo.dto.ActiveChangeRequest;
import com.safelink.safelink_limpopo.dto.AdminUserResponse;
import com.safelink.safelink_limpopo.dto.AuditLogResponse;
import com.safelink.safelink_limpopo.dto.RoleChangeRequest;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.AuditService;
import com.safelink.safelink_limpopo.service.UserAdminService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ADMINISTRATORS ONLY. The check is on the server: @PreAuthorize on the class covers every method,
 * so a moderator or a community member gets 403 even if they call the address by hand.
 *
 *   GET   /api/admin/users              all users with role and active status
 *   PATCH /api/admin/users/{id}/role    {"role": "MODERATOR"}
 *   PATCH /api/admin/users/{id}/active  {"active": false}
 *   GET   /api/admin/audit?action=      the latest 100 audit entries, newest first
 *   GET   /api/admin/audit/actions      the action names for the filter
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Autowired private UserAdminService userAdminService;
    @Autowired private AuditService auditService;
    @Autowired private UserRepository userRepository;

    private User currentUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElseThrow();
    }

    @GetMapping("/users")
    public List<AdminUserResponse> users() {
        return userAdminService.allUsers().stream().map(AdminUserResponse::from).toList();
    }

    @PatchMapping("/users/{id}/role")
    public AdminUserResponse changeRole(@PathVariable Long id, @Valid @RequestBody RoleChangeRequest body,
                                        Authentication authentication) {
        return AdminUserResponse.from(userAdminService.changeRole(id, body.role(), currentUser(authentication)));
    }

    @PatchMapping("/users/{id}/active")
    public AdminUserResponse setActive(@PathVariable Long id, @Valid @RequestBody ActiveChangeRequest body,
                                       Authentication authentication) {
        return AdminUserResponse.from(userAdminService.setActive(id, body.active(), currentUser(authentication)));
    }

    @GetMapping("/audit")
    public List<AuditLogResponse> audit(@RequestParam(required = false) String action) {
        return auditService.latest(action).stream().map(AuditLogResponse::from).toList();
    }

    @GetMapping("/audit/actions")
    public List<String> auditActions() {
        return auditService.actionNames();
    }
}
