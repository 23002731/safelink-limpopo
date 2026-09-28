package com.safelink.safelink_limpopo.dto;

import java.util.List;

/**
 * The numbers on the moderator dashboard. Only moderators and administrators can read them,
 * so these are exact counts (unlike the public statistics, which hide counts below 5).
 */
public record ModeratorStats(
        long pendingTotal,                 // incidents waiting in the queue
        List<Count> unresolvedByType,      // incidents that are not RESOLVED or REJECTED yet, by type
        long verifiedCount,                // how many incidents the average below is based on
        Double averageHoursToVerify,       // average time from report to verification, or null if none yet
        List<Count> missingPersons) {      // missing person cases by outcome

    public record Count(String key, long count) {
    }
}
