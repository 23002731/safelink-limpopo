package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentStatus;
import com.safelink.safelink_limpopo.entity.IncidentType;

import java.time.LocalDateTime;

/**
 * One incident in the moderator queue.
 * assignedTo = the username of the moderator it is assigned to (or null).
 * reportedByMe = true when the moderator who is looking reported it themselves. That is the only thing
 * said about the reporter, and it lets the page switch off Verify and Reject for that incident.
 */
public record QueueItem(Long id, IncidentType incidentType, String description, String locationText,
                        LocalDateTime dateTimeReported, IncidentStatus status, String assignedTo,
                        boolean reportedByMe) {

    public static QueueItem from(Incident incident, Long viewerId) {
        boolean mine = incident.getReportedBy() != null && incident.getReportedBy().getId().equals(viewerId);
        String assigned = incident.getAssignedTo() == null ? null : incident.getAssignedTo().getUsername();
        return new QueueItem(incident.getId(), incident.getIncidentType(), incident.getDescription(),
                incident.getLocationText(), incident.getDateTimeReported(), incident.getStatus(), assigned, mine);
    }
}
