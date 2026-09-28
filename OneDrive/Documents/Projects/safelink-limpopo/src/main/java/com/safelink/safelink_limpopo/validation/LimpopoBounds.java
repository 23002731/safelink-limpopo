package com.safelink.safelink_limpopo.validation;

/**
 * The rough edges of Limpopo province, used to check the map pin of a report.
 * The frontend uses the same numbers (src/geo.js) - keep them in sync.
 * They are Strings because that is what @DecimalMin / @DecimalMax need.
 */
public final class LimpopoBounds {

    public static final String MIN_LATITUDE = "-25.9";
    public static final String MAX_LATITUDE = "-22.0";
    public static final String MIN_LONGITUDE = "26.3";
    public static final String MAX_LONGITUDE = "32.1";

    public static final String MESSAGE = "The map pin must be inside Limpopo";

    private LimpopoBounds() { }
}
