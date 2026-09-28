package com.safelink.safelink_limpopo.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

/** Body for POST /api/sos. Everything is optional: with no location the SOS is sent without a map link. */
public record SosRequest(
        @DecimalMin(value = "-90", message = "Latitude must be between -90 and 90")
        @DecimalMax(value = "90", message = "Latitude must be between -90 and 90")
        Double latitude,

        @DecimalMin(value = "-180", message = "Longitude must be between -180 and 180")
        @DecimalMax(value = "180", message = "Longitude must be between -180 and 180")
        Double longitude,

        @Size(max = 500, message = "Message must be 500 characters or fewer")
        String message
) { }
