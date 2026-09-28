package com.safelink.safelink_limpopo.validation;

import java.nio.charset.StandardCharsets;

/**
 * THE one place where the password rule is defined.
 * Used by @StrongPassword, which is put on the register and reset-password requests.
 *
 * Rule: at least 8 characters, with an uppercase letter, a lowercase letter,
 * a digit and a special character.
 *
 * "Special character" = anything that is not an English letter, a digit or a space.
 * The frontend checklist (src/passwordRules.js) uses the same definitions - keep them in sync.
 */
public final class PasswordRules {

    public static final int MIN_LENGTH = 8;
    // BCrypt (our password hasher) can only use the first 72 bytes, so longer passwords are refused.
    public static final int MAX_BYTES = 72;

    public static final String MESSAGE =
            "Password must be 8 to 72 characters and include an uppercase letter, "
            + "a lowercase letter, a digit and a special character";

    private PasswordRules() { }

    public static boolean isStrong(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return false;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            return false;
        }
        boolean upper = false, lower = false, digit = false, special = false;
        for (char c : password.toCharArray()) {
            if (c >= 'A' && c <= 'Z') upper = true;
            else if (c >= 'a' && c <= 'z') lower = true;
            else if (c >= '0' && c <= '9') digit = true;
            else if (!Character.isWhitespace(c)) special = true;
        }
        return upper && lower && digit && special;
    }
}
