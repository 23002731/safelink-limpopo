package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.dto.ModeratorStats;
import com.safelink.safelink_limpopo.dto.ModeratorStats.Count;
import com.safelink.safelink_limpopo.dto.QueueItem;
import com.safelink.safelink_limpopo.entity.AuditAction;
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentStatus;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The moderator dashboard: the queue of PENDING incidents, verify / reject, assignment and the numbers.
 * Who may call this (MODERATOR and ADMIN) is decided in ModeratorController.
 */
@Service
public class ModeratorService {

    // "Unresolved" = still needs attention
    private static final Set<IncidentStatus> UNRESOLVED =
            EnumSet.of(IncidentStatus.PENDING, IncidentStatus.VERIFIED, IncidentStatus.IN_PROGRESS);

    @Autowired private IncidentRepository incidentRepository;
    @Autowired private MissingPersonCaseRepository missingPersonRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private OutcomeService outcomeService;
    @Autowired private AuditService auditService;

    // ---------- the queue ----------

    /**
     * The PENDING incidents, oldest first. All filters are optional:
     * type = exact type, place = part of the place text (any letter case), from / to = report date (both days included).
     * The filtering is done here in Java: the queue is short, and this stays simple.
     */
    @Transactional(readOnly = true)
    public List<QueueItem> queue(User viewer, IncidentType type, String place, LocalDate from, LocalDate to) {
        String words = place == null ? "" : place.trim().toLowerCase();
        return incidentRepository.findByStatusOrderByDateTimeReportedAsc(IncidentStatus.PENDING).stream()
                .filter(i -> type == null || i.getIncidentType() == type)
                .filter(i -> words.isEmpty()
                        || (i.getLocationText() != null && i.getLocationText().toLowerCase().contains(words)))
                .filter(i -> from == null || !i.getDateTimeReported().toLocalDate().isBefore(from))
                .filter(i -> to == null || !i.getDateTimeReported().toLocalDate().isAfter(to))
                .map(i -> QueueItem.from(i, viewer.getId()))
                .toList();
    }

    // ---------- verify / reject ----------

    /** PENDING -> VERIFIED. (OutcomeService refuses it if the moderator reported the incident.) */
    @Transactional
    public Incident verify(Long id, User moderator) {
        requirePending(id);
        return outcomeService.changeIncident(id, IncidentStatus.VERIFIED, null, moderator);
    }

    /** PENDING -> REJECTED. The reason is stored on the incident and on the timeline. */
    @Transactional
    public Incident reject(Long id, String reason, User moderator) {
        requirePending(id);
        return outcomeService.changeIncident(id, IncidentStatus.REJECTED, reason, moderator);
    }

    private void requirePending(Long id) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        if (incident.getStatus() != IncidentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only pending incidents can be verified or rejected.");
        }
    }

    // ---------- assignment ----------

    /** The people an incident can be assigned to: active moderators and administrators. */
    @Transactional(readOnly = true)
    public List<User> assignableModerators() {
        return userRepository.findByRoleInAndActiveTrueOrderByUsernameAsc(List.of(Role.MODERATOR, Role.ADMIN));
    }

    /** Assigns an incident to a moderator, or removes the assignment when moderatorId is null. */
    @Transactional
    public Incident assign(Long incidentId, Long moderatorId, User actor) {
        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));

        String details;
        if (moderatorId == null) {
            incident.setAssignedTo(null);
            details = "Assignment removed";
        } else {
            User moderator = userRepository.findById(moderatorId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Moderator not found"));
            boolean canModerate = moderator.getRole() == Role.MODERATOR || moderator.getRole() == Role.ADMIN;
            if (!canModerate || !moderator.isActive()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can only assign to an active moderator.");
            }
            incident.setAssignedTo(moderator);
            details = "Assigned to " + moderator.getUsername();
        }
        incidentRepository.save(incident);
        auditService.log(actor, AuditAction.ASSIGNED, OutcomeService.INCIDENT, incidentId, details);
        return incident;
    }

    // ---------- the numbers ----------

    @Transactional(readOnly = true)
    public ModeratorStats stats() {
        // Unresolved incidents by type
        List<Count> unresolved = new ArrayList<>();
        for (IncidentType type : IncidentType.values()) {
            unresolved.add(new Count(type.name(), incidentRepository.countByIncidentTypeAndStatusIn(type, UNRESOLVED)));
        }

        // Average time from report to verification, in hours (one decimal)
        List<Incident> verified = incidentRepository.findByVerifiedAtIsNotNull();
        Double averageHours = null;
        if (!verified.isEmpty()) {
            double totalMinutes = 0;
            for (Incident incident : verified) {
                totalMinutes += Duration.between(incident.getDateTimeReported(), incident.getVerifiedAt()).toMinutes();
            }
            averageHours = Math.round(totalMinutes / verified.size() / 60.0 * 10) / 10.0;
        }

        // Missing person outcomes. A case closed for the saddest reason is counted as "closed",
        // the same as everywhere else in the app.
        long closed = missingPersonRepository.countByStatus(MissingPersonStatus.CLOSED)
                + missingPersonRepository.countByStatus(MissingPersonStatus.FOUND_DECEASED);
        List<Count> missing = List.of(
                new Count("MISSING", missingPersonRepository.countByStatus(MissingPersonStatus.MISSING)),
                new Count("FOUND_SAFE", missingPersonRepository.countByStatus(MissingPersonStatus.FOUND_SAFE)),
                new Count("CLOSED", closed));

        return new ModeratorStats(incidentRepository.countByStatus(IncidentStatus.PENDING), unresolved,
                verified.size(), averageHours, missing);
    }
}
