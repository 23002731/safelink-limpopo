package com.safelink.safelink_limpopo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The short reason a moderator gives when rejecting an incident. It is stored with the incident. */
public record RejectRequest(
        @NotBlank(message = "Please give a short reason")
        @Size(max = 300, message = "The reason must be 300 characters or fewer")
        String reason) {
}
