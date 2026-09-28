package com.safelink.safelink_limpopo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * What a moderator sends to change an outcome: the new status (as text, for example "FOUND_SAFE")
 * and a short plain-language note (for example "Help received" or "Police responded").
 * Which statuses and whether the note is required is checked in OutcomeService.
 */
public record OutcomeChangeRequest(
        @NotBlank(message = "Status is required")
        String status,

        @Size(max = 300, message = "The note must be 300 characters or fewer")
        String note) {
}
