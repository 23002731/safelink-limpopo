package com.safelink.safelink_limpopo.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Runs PasswordRules. A missing/blank password is left to @NotBlank, so only one message shows. */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        return PasswordRules.isStrong(value);
    }
}
