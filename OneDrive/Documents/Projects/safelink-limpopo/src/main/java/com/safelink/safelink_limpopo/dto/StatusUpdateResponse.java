package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import com.safelink.safelink_limpopo.entity.StatusUpdate;

import java.time.LocalDateTime;

/**
 * One timeline line as the public sees it: the new status, the note and the time.
 * It does NOT contain who made the change.
 */
public record StatusUpdateResponse(String status, String note, LocalDateTime changedAt) {

    public static StatusUpdateResponse from(StatusUpdate update) {
        // FOUND_DECEASED is never shown publicly: it appears as a closed case, without its note
        if (MissingPersonStatus.FOUND_DECEASED.name().equals(update.getNewStatus())) {
            return new StatusUpdateResponse(MissingPersonStatus.CLOSED.name(), null, update.getChangedAt());
        }
        return new StatusUpdateResponse(update.getNewStatus(), update.getNote(), update.getChangedAt());
    }
}
