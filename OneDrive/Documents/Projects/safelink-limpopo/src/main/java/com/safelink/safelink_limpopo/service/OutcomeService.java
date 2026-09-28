package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.dto.RequestSummary;
import com.safelink.safelink_limpopo.dto.StatusUpdateResponse;
import com.safelink.safelink_limpopo.entity.ConfirmationRequest;
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentStatus;
import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import com.safelink.safelink_limpopo.entity.StatusUpdate;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.ConfirmationRequestRepository;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import com.safelink.safelink_limpopo.repository.StatusUpdateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Everything about the OUTCOME of a case (an incident or a missing person case):
 *   - a moderator changes the status (and the change is written to the timeline),
 *   - an ordinary user only sends a REQUEST that a moderator must confirm,
 *   - reading the timeline and the open requests.
 *
 * Who is allowed to call what is decided in the controller (@PreAuthorize); this class does the work.
 */
@Service
public class OutcomeService {

    // The two kinds of case. They are stored as text in status_updates and confirmation_requests.
    public static final String INCIDENT = "INCIDENT";
    public static final String MISSING_PERSON = "MISSING_PERSON";

    @Autowired private IncidentRepository incidentRepository;
    @Autowired private MissingPersonCaseRepository missingPersonRepository;
    @Autowired private StatusUpdateRepository updateRepository;
    @Autowired private ConfirmationRequestRepository requestRepository;

    // ---------- Moderator: change the status ----------

    /** Sets any incident status, writes the timeline line and closes the open requests of the case. */
    @Transactional
    public Incident changeIncident(Long id, IncidentStatus status, String note, User by) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        incident.setStatus(status);
        incidentRepository.save(incident);
        recordChange(INCIDENT, id, status.name(), note, by);
        return incident;
    }

    /** Sets any missing person status, writes the timeline line and closes the open requests of the case. */
    @Transactional
    public MissingPersonCase changeMissingPerson(Long id, MissingPersonStatus status, String note, User by) {
        MissingPersonCase found = missingPersonRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Case not found"));
        found.setStatus(status);
        missingPersonRepository.save(found);
        recordChange(MISSING_PERSON, id, status.name(), note, by);
        return found;
    }

    /** The "outcome" button for incidents: only IN_PROGRESS or RESOLVED, and a note is required. */
    @Transactional
    public Incident incidentOutcome(Long id, String statusText, String note, User by) {
        IncidentStatus status = parse(IncidentStatus.class, statusText);
        if (status != IncidentStatus.IN_PROGRESS && status != IncidentStatus.RESOLVED) {
            throw bad("Status must be IN_PROGRESS or RESOLVED");
        }
        String cleanNote = clean(note);
        if (cleanNote == null) {
            throw bad("Please write a short note, for example \"Help received\" or \"Police responded\"");
        }
        return changeIncident(id, status, cleanNote, by);
    }

    /** The "outcome" button for missing persons: only FOUND_SAFE or CLOSED. CLOSED needs a reason. */
    @Transactional
    public MissingPersonCase missingPersonOutcome(Long id, String statusText, String note, User by) {
        MissingPersonStatus status = parse(MissingPersonStatus.class, statusText);
        if (status != MissingPersonStatus.FOUND_SAFE && status != MissingPersonStatus.CLOSED) {
            throw bad("Status must be FOUND_SAFE or CLOSED");
        }
        String cleanNote = clean(note);
        if (status == MissingPersonStatus.CLOSED && cleanNote == null) {
            throw bad("Please give a short reason for closing the case");
        }
        return changeMissingPerson(id, status, cleanNote, by);
    }

    // ---------- Ordinary user: only a request ----------

    /** "Help was received": allowed while the incident is still open. Nothing on the incident changes. */
    @Transactional
    public void requestIncidentHelp(Long id, User user) {
        Incident incident = incidentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Incident not found"));
        if (incident.getStatus() == IncidentStatus.RESOLVED || incident.getStatus() == IncidentStatus.REJECTED) {
            throw bad("This incident is already closed");
        }
        saveRequest(INCIDENT, id, user);
    }

    /** "This person has been found": allowed while the person is still missing. Nothing on the case changes. */
    @Transactional
    public void requestPersonFound(Long id, User user) {
        MissingPersonCase found = missingPersonRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Case not found"));
        if (found.getStatus() != MissingPersonStatus.MISSING) {
            throw bad("This case is already closed");
        }
        saveRequest(MISSING_PERSON, id, user);
    }

    private void saveRequest(String caseType, Long caseId, User user) {
        // A second click from the same person does not create a second request
        if (requestRepository.existsByCaseTypeAndCaseIdAndRequestedByAndHandledFalse(caseType, caseId, user)) {
            return;
        }
        ConfirmationRequest request = new ConfirmationRequest();
        request.setCaseType(caseType);
        request.setCaseId(caseId);
        request.setRequestedBy(user);
        requestRepository.save(request);
    }

    // ---------- Reading ----------

    /** The timeline of one case, oldest first. 404 if the case does not exist. */
    @Transactional(readOnly = true)
    public List<StatusUpdateResponse> timeline(String caseType, Long caseId) {
        boolean exists = INCIDENT.equals(caseType) ? incidentRepository.existsById(caseId)
                : missingPersonRepository.existsById(caseId);
        if (!exists) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Case not found");
        }
        return updateRepository.findByCaseTypeAndCaseIdOrderByChangedAtAscIdAsc(caseType, caseId)
                .stream().map(StatusUpdateResponse::from).toList();
    }

    /** The requests a moderator still has to look at. */
    @Transactional(readOnly = true)
    public List<RequestSummary> openRequests() {
        return requestRepository.findByHandledFalseOrderByRequestedAtDesc().stream()
                .map(r -> new RequestSummary(r.getId(), r.getCaseType(), r.getCaseId(),
                        titleOf(r.getCaseType(), r.getCaseId()), r.getRequestedAt()))
                .toList();
    }

    /** A moderator looked at the requests of a case and does not confirm them. The case stays as it is. */
    @Transactional
    public void dismissRequests(String caseType, Long caseId) {
        markHandled(caseType, caseId);
    }

    /** Called when a case is deleted: its timeline and requests go with it. */
    @Transactional
    public void deleteRelated(String caseType, Long caseId) {
        updateRepository.deleteByCaseTypeAndCaseId(caseType, caseId);
        requestRepository.deleteByCaseTypeAndCaseId(caseType, caseId);
    }

    // ---------- helpers ----------

    // Writes one timeline line and marks the open requests of that case as handled
    private void recordChange(String caseType, Long caseId, String newStatus, String note, User by) {
        StatusUpdate update = new StatusUpdate();
        update.setCaseType(caseType);
        update.setCaseId(caseId);
        update.setNewStatus(newStatus);
        update.setNote(clean(note));
        update.setChangedBy(by);
        updateRepository.save(update);
        markHandled(caseType, caseId);
    }

    private void markHandled(String caseType, Long caseId) {
        for (ConfirmationRequest request : requestRepository.findByCaseTypeAndCaseIdAndHandledFalse(caseType, caseId)) {
            request.setHandled(true);
            requestRepository.save(request);
        }
    }

    // A short line for the moderator's list of requests
    private String titleOf(String caseType, Long caseId) {
        if (INCIDENT.equals(caseType)) {
            return incidentRepository.findById(caseId)
                    .map(i -> "Incident: " + i.getIncidentType() + (i.getLocationText() != null ? ", " + i.getLocationText() : ""))
                    .orElse("Incident (deleted)");
        }
        return missingPersonRepository.findById(caseId)
                .map(c -> "Missing person: " + c.getFullName())
                .orElse("Missing person (deleted)");
    }

    // Turns the text "FOUND_SAFE" into the enum value, or answers 400 if it is not a real status
    private <E extends Enum<E>> E parse(Class<E> type, String text) {
        try {
            return Enum.valueOf(type, text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw bad("Unknown status: " + text);
        }
    }

    // Trims the note; an empty note becomes null
    private String clean(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        return note.trim();
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
