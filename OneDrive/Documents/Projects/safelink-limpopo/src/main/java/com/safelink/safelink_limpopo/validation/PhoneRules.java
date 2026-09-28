package com.safelink.safelink_limpopo.validation;

import java.util.regex.Pattern;

/**
 * THE one place where the South African cell number rule is defined.
 * Used by @SouthAfricanCell and when saving a contact.
 *
 * Accepted: 082 123 4567, 0821234567, +27 82 123 4567, 27821234567
 * (spaces, dashes and brackets are ignored).
 * A cell number has 9 digits after the 0 / +27, starting 6x, 7x or 81-84.
 * (This keeps out toll-free 080x and premium 086x numbers.)
 *
 * Numbers are stored as +27XXXXXXXXX. That form works for sms: links,
 * and WhatsApp needs it without the "+" (the frontend removes it).
 */
public final class PhoneRules {

    public static final String MESSAGE =
            "Enter a South African cell number, for example 082 123 4567 or +27 82 123 4567";

    private static final Pattern NINE_DIGITS = Pattern.compile("(6\\d|7\\d|8[1-4])\\d{7}");

    private PhoneRules() { }

    /** Returns the number as +27XXXXXXXXX, or null if it is not a valid SA cell number. */
    public static String normalize(String input) {
        if (input == null) {
            return null;
        }
        String s = input.replaceAll("[\\s\\-()]", "");
        String national;
        if (s.startsWith("+27")) national = s.substring(3);
        else if (s.startsWith("27")) national = s.substring(2);
        else if (s.startsWith("0")) national = s.substring(1);
        else return null;

        return NINE_DIGITS.matcher(national).matches() ? "+27" + national : null;
    }
}
