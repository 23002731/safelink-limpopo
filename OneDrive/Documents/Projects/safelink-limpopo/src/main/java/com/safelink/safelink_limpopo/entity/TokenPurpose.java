package com.safelink.safelink_limpopo.entity;

/** What an emailed token is for. */
public enum TokenPurpose {
    EMAIL_VERIFICATION,   // valid for 24 hours
    PASSWORD_RESET        // valid for 30 minutes
}
