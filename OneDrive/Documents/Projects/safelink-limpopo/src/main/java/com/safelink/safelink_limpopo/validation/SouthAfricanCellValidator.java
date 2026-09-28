package com.safelink.safelink_limpopo.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Runs PhoneRules. A blank number is left to @NotBlank, so only one message shows. */
public class SouthAfricanCellValidator implements ConstraintValidator<SouthAfricanCell, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        return PhoneRules.normalize(value) != null;
    }
}
