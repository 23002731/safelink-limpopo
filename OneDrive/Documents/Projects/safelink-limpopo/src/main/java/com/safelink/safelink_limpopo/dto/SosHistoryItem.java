package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.SosEvent;

import java.time.LocalDateTime;

/** One line of the SOS history. It says whether a location was shared, but does not send it back. */
public record SosHistoryItem(Long id, LocalDateTime sentAt, int numberSent, boolean locationShared) {

    public SosHistoryItem(SosEvent e) {
        this(e.getId(), e.getCreatedAt(), e.getNumberSent(), e.getLatitude() != null);
    }
}
