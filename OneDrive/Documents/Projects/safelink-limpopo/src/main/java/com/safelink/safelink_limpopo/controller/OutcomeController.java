package com.safelink.safelink_limpopo.controller;

import com.safelink.safelink_limpopo.dto.IncidentResponse;
import com.safelink.safelink_limpopo.dto.MissingPersonResponse;
import com.safelink.safelink_limpopo.dto.OutcomeChangeRequest;
import com.safelink.safelink_limpopo.dto.RequestSummary;
import com.safelink.safelink_limpopo.dto.StatusUpdateResponse;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.OutcomeService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Outcomes of cases.
 *
 *   Moderators / administrators only (enforced here with @PreAuthorize, not just by hiding buttons):
 *     POST /api/incidents/{id}/outcome              IN_PROGRESS or RESOLVED, with a note
 *     POST /api/missing-persons/{id}/outcome        FOUND_SAFE or CLOSED (CLOSED needs a reason)
 *     GET  /api/requests                            the requests waiting for a moderator
 *     POST /api/.../{id}/requests/dismiss           "not confirmed": the requests are closed, the case stays
 *   Any logged-in user (only sends a request, nothing changes publicly):
 *     POST /api/incidents/{id}/help-request         "Help was received"
 *     POST /api/missing-persons/{id}/found-request  "This person has been found"
 *   Everybody (public timeline, no names):
 *     GET  /api/incidents/{id}/updates
 *     GET  /api/missing-persons/{id}/updates
 */
@RestController
@RequestMapping("/api")
public class OutcomeController {

    private static final String MODERATOR = "hasAnyRole('MODERATOR', 'ADMIN')";

    @Autowired private OutcomeService outcomeService;
    @Autowired private UserRepository userRepository;

    private User currentUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElseThrow();
    }

    // ---------- moderators ----------

    @PostMapping("/incidents/{id}/outcome")
    @PreAuthorize(MODERATOR)
    public IncidentResponse incidentOutcome(@PathVariable Long id, @Valid @RequestBody OutcomeChangeRequest body,
                                            Authentication authentication) {
        return new IncidentResponse(
                outcomeService.incidentOutcome(id, body.status(), body.note(), currentUser(authentication)));
    }

    @PostMapping("/missing-persons/{id}/outcome")
    @PreAuthorize(MODERATOR)
    public MissingPersonResponse missingPersonOutcome(@PathVariable Long id, @Valid @RequestBody OutcomeChangeRequest body,
                                                      Authentication authentication) {
        return new MissingPersonResponse(
                outcomeService.missingPersonOutcome(id, body.status(), body.note(), currentUser(authentication)));
    }

    @GetMapping("/requests")
    @PreAuthorize(MODERATOR)
    public List<RequestSummary> openRequests() {
        return outcomeService.openRequests();
    }

    @PostMapping("/incidents/{id}/requests/dismiss")
    @PreAuthorize(MODERATOR)
    public Map<String, String> dismissIncidentRequests(@PathVariable Long id) {
        outcomeService.dismissRequests(OutcomeService.INCIDENT, id);
        return Map.of("message", "The requests were closed. The incident was not changed.");
    }

    @PostMapping("/missing-persons/{id}/requests/dismiss")
    @PreAuthorize(MODERATOR)
    public Map<String, String> dismissMissingPersonRequests(@PathVariable Long id) {
        outcomeService.dismissRequests(OutcomeService.MISSING_PERSON, id);
        return Map.of("message", "The requests were closed. The case was not changed.");
    }

    // ---------- any logged-in user: a request only ----------

    @PostMapping("/incidents/{id}/help-request")
    public Map<String, String> helpRequest(@PathVariable Long id, Authentication authentication) {
        outcomeService.requestIncidentHelp(id, currentUser(authentication));
        return Map.of("message", "Thank you. A moderator will check this before anything changes.");
    }

    @PostMapping("/missing-persons/{id}/found-request")
    public Map<String, String> foundRequest(@PathVariable Long id, Authentication authentication) {
        outcomeService.requestPersonFound(id, currentUser(authentication));
        return Map.of("message", "Thank you. A moderator will check this before anything changes.");
    }

    // ---------- public timeline ----------

    @GetMapping("/incidents/{id}/updates")
    public List<StatusUpdateResponse> incidentUpdates(@PathVariable Long id) {
        return outcomeService.timeline(OutcomeService.INCIDENT, id);
    }

    @GetMapping("/missing-persons/{id}/updates")
    public List<StatusUpdateResponse> missingPersonUpdates(@PathVariable Long id) {
        return outcomeService.timeline(OutcomeService.MISSING_PERSON, id);
    }
}
