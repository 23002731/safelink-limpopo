package com.safelink.safelink_limpopo;

import com.safelink.safelink_limpopo.validation.PhoneRules;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Checks the South African cell number rule. No Spring, no database. */
class PhoneRulesTest {

    @Test
    void differentWaysOfWritingTheSameNumberBecomeOneForm() {
        for (String input : new String[]{"082 123 4567", "0821234567", "+27 82 123 4567", "27821234567",
                "+27(82)123-4567", "  082 123 4567  "}) {
            assertEquals("+27821234567", PhoneRules.normalize(input), input);
        }
    }

    @Test
    void mobilePrefixesAreAccepted() {
        for (String input : new String[]{"0601234567", "0711234567", "0761234567", "0791234567", "0811234567", "0841234567"}) {
            assertEquals("+27" + input.substring(1), PhoneRules.normalize(input), input);
        }
    }

    @Test
    void thingsThatAreNotSouthAfricanCellNumbersAreRefused() {
        for (String input : new String[]{null, "", "   ", "12345", "082123456", "08212345678", "+1 555 123 4567",
                "0800 428 428", "0861 322 322", "0111234567", "0121234567", "abc", "082 123 456a", "+2782123456"}) {
            assertNull(PhoneRules.normalize(input), String.valueOf(input));
        }
    }
}
