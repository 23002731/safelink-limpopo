package com.safelink.safelink_limpopo.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

/** Put @SouthAfricanCell on a phone field to apply PhoneRules. */
@Documented
@Constraint(validatedBy = SouthAfricanCellValidator.class)
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface SouthAfricanCell {
    String message() default PhoneRules.MESSAGE;
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
