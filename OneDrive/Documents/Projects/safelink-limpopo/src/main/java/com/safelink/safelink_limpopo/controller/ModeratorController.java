package com.safelink.safelink_limpopo.controller;

import com.safelink.safelink_limpopo.dto.AssignRequest;
import com.safelink.safelink_limpopo.dto.IncidentResponse;
import com.safelink.safelink_limpopo.dto.ModeratorInfo;
import com.safelink.safelink_limpopo.dto.ModeratorStats;
import com.safelink.safelink_limpopo.dto.QueueItem;
import com.safelink.safelink_limpopo.dto.RejectRequest;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.ModeratorService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * MODERATORS AND ADMINISTRATORS ONLY (checked on the server by @PreAuthorize on the class).
 *
 *   GET  /api/moderator/queue?type=&place=&from=&to=   pending incidents, oldest first
 *   GET  /api/moderator/stats                          the dashboard numbers
 *   GET  /api/moderator/moderators                     who an incident can be assigned to
 *   POST /api/moderator/incidents/{id}/verify
 *   POST /api/moderator/incidents/{id}/reject          {"reason": "..."}
 *   POST /api/moderator/incidents/{id}/assign          {"moderatorId": 5}  (null = remove)
 */
@RestController
@RequestMapping("/api/moderator")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public class ModeratorController {

    @Autowired private ModeratorService moderatorService;
    @Autowired private UserRepository userRepository;

    private User currentUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElseThrow();
    }

    @GetMapping("/queue")
    public List<QueueItem> queue(@RequestParam(required = false) IncidentType type,
                                 @RequestParam(required = false) String place,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                 Authentication authentication) {
        return moderatorService.queue(currentUser(authentication), type, place, from, to);
    }

    @GetMapping("/stats")
    public ModeratorStats stats() {
        return moderatorService.stats();
    }

    @GetMapping("/moderators")
    public List<ModeratorInfo> moderators() {
        return moderatorService.assignableModerators().stream()
                .map(u -> new ModeratorInfo(u.getId(), u.getUsername())).toList();
    }

    @PostMapping("/incidents/{id}/verify")
    public IncidentResponse verify(@PathVariable Long id, Authentication authentication) {
        return new IncidentResponse(moderatorService.verify(id, currentUser(authentication)));
    }

    @PostMapping("/incidents/{id}/reject")
    public IncidentResponse reject(@PathVariable Long id, @Valid @RequestBody RejectRequest body,
                                   Authentication authentication) {
        return new IncidentResponse(moderatorService.reject(id, body.reason(), currentUser(authentication)));
    }

    @PostMapping("/incidents/{id}/assign")
    public IncidentResponse assign(@PathVariable Long id, @RequestBody AssignRequest body, Authentication authentication) {
        return new IncidentResponse(moderatorService.assign(id, body.moderatorId(), currentUser(authentication)));
    }
}
