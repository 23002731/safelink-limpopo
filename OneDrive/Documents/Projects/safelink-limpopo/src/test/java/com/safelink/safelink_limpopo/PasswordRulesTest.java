package com.safelink.safelink_limpopo;

import com.safelink.safelink_limpopo.dto.RegisterRequest;
import com.safelink.safelink_limpopo.dto.ResetPasswordRequest;
import com.safelink.safelink_limpopo.validation.PasswordRules;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the password rule. These are plain unit tests: no database, no Spring.
 */
class PasswordRulesTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void acceptsAStrongPassword() {
        assertTrue(PasswordRules.isStrong("Str0ng!Pass"));
    }

    @Test
    void rejectsPasswordShorterThan8Characters() {
        assertFalse(PasswordRules.isStrong("Ab1!xyz"));   // 7 characters
    }

    @Test
    void acceptsExactly8Characters() {
        assertTrue(PasswordRules.isStrong("Ab1!xyzw"));
    }

    @Test
    void rejectsPasswordWithoutUppercase() {
        assertFalse(PasswordRules.isStrong("str0ng!pass"));
    }

    @Test
    void rejectsPasswordWithoutLowercase() {
        assertFalse(PasswordRules.isStrong("STR0NG!PASS"));
    }

    @Test
    void rejectsPasswordWithoutDigit() {
        assertFalse(PasswordRules.isStrong("Strong!Pass"));
    }

    @Test
    void rejectsPasswordWithoutSpecialCharacter() {
        assertFalse(PasswordRules.isStrong("Str0ngPass1"));
    }

    @Test
    void aSpaceIsNotASpecialCharacter() {
        assertFalse(PasswordRules.isStrong("Str0ng Pass"));
    }

    @Test
    void rejectsNull() {
        assertFalse(PasswordRules.isStrong(null));
    }

    @Test
    void rejectsPasswordLongerThan72Bytes() {
        String tooLong = "Aa1!" + "x".repeat(70);   // 74 characters
        assertFalse(PasswordRules.isStrong(tooLong));
    }

    // ---- The same rule is applied by the request objects (register and reset) ----

    private RegisterRequest registerRequest(String password) {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("someone");
        request.setEmail("someone@example.test");
        request.setPassword(password);
        return request;
    }

    @Test
    void registerRequestUsesThePasswordRule() {
        assertTrue(validator.validate(registerRequest("Str0ng!Pass")).isEmpty());

        var violations = validator.validate(registerRequest("password"));
        assertEquals(1, violations.size());
        assertEquals("password", violations.iterator().next().getPropertyPath().toString());
        assertEquals(PasswordRules.MESSAGE, violations.iterator().next().getMessage());
    }

    @Test
    void resetPasswordRequestUsesTheSamePasswordRule() {
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken("some-token");

        request.setNewPassword("Str0ng!Pass");
        assertTrue(validator.validate(request).isEmpty());

        request.setNewPassword("password");
        var violations = validator.validate(request);
        assertEquals(1, violations.size());
        assertEquals("newPassword", violations.iterator().next().getPropertyPath().toString());
        assertEquals(PasswordRules.MESSAGE, violations.iterator().next().getMessage());
    }

    @Test
    void blankPasswordGivesOnlyTheRequiredMessage() {
        // @NotBlank reports "required"; the strength rule stays quiet so there is one clear message
        var violations = validator.validate(registerRequest(""));
        assertEquals(1, violations.size());
        assertEquals("Password is required", violations.iterator().next().getMessage());
    }
}
