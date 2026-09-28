package com.safelink.safelink_limpopo.dto;

import java.util.List;

/**
 * The public statistics: numbers only. There are no names, places or single reports in here.
 *
 * Every number is a Row. A count below 5 is hidden (value = null, text = "fewer than 5"),
 * so nobody can point at one or two people in a small group.
 */
public record StatsResponse(
        String note,
        Row totalReports,
        List<Row> byType,            // incidents by type, plus the missing person cases
        List<Row> byStatus,          // incidents by status
        List<Row> perMonth,          // reports (incidents + missing person cases) in each of the last 6 months
        List<Row> missingPersons) {  // still missing / found safe

    // Counts below this are not shown
    public static final int HIDE_BELOW = 5;

    public record Row(String key, Integer value, String text) {

        public static Row of(String key, long count) {
            if (count < HIDE_BELOW) {
                return new Row(key, null, "fewer than " + HIDE_BELOW);
            }
            return new Row(key, (int) count, String.valueOf(count));
        }
    }
}
