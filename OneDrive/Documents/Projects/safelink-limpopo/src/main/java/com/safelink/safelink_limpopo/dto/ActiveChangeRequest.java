package com.safelink.safelink_limpopo.dto;

import jakarta.validation.constraints.NotNull;

/** true = reactivate the account, false = deactivate it. */
public record ActiveChangeRequest(@NotNull(message = "Active is required") Boolean active) {
}
