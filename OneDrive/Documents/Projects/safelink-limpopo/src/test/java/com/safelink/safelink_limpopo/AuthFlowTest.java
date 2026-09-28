package com.safelink.safelink_limpopo;

import com.safelink.safelink_limpopo.entity.AuthToken;
import com.safelink.safelink_limpopo.entity.TokenPurpose;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.AuthTokenRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.EmailService;
import com.safelink.safelink_limpopo.service.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests email verification, forgot/reset password and the login block.
 *
 * - @Transactional: every test is rolled back at the end, so NO test data is left in the database.
 * - @MockitoBean EmailService: replaces the real email sender, so NO real email can ever be sent.
 *   We also use it to "catch" the token that would have been emailed.
 * - Every test uses a unique random username/email.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthFlowTest {

    private static final String STRONG_PASSWORD = "Str0ng!Pass";
    private static final String NEW_PASSWORD = "N3w!Password";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthTokenRepository tokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private EmailService emailService;

    private String username;
    private String email;

    @BeforeEach
    void makeUniqueNames() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        username = "test_" + unique;
        email = "test_" + unique + "@example.test";
    }

    // ---------- helpers ----------

    private ResultActions postJson(String url, String json) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions register(String password) throws Exception {
        return postJson("/api/auth/register",
                "{\"username\":\"" + username + "\",\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions login(String password) throws Exception {
        return postJson("/api/auth/login", "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions verifyEmail(String token) throws Exception {
        return mockMvc.perform(get("/api/auth/verify-email").param("token", token));
    }

    private ResultActions resetPassword(String token, String newPassword) throws Exception {
        return postJson("/api/auth/reset-password",
                "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}");
    }

    /** Saves a user straight into the (rolled back) test database. */
    private User saveUser(boolean verified) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(STRONG_PASSWORD));
        user.setEmailVerified(verified);
        return userRepository.save(user);
    }

    /** Saves a token with a chosen expiry time and returns the raw token (like the one in the email). */
    private String saveToken(User user, TokenPurpose purpose, LocalDateTime expiresAt) {
        String rawToken = "test-token-" + UUID.randomUUID();
        tokenRepository.save(new AuthToken(user, TokenService.hash(rawToken), purpose, expiresAt));
        return rawToken;
    }

    /** Registers the user and returns the token that "was emailed" (caught from the mocked EmailService). */
    private String registerAndCatchToken() throws Exception {
        register(STRONG_PASSWORD).andExpect(status().isOk());
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendVerificationEmail(eq(email), eq(username), token.capture());
        return token.getValue();
    }

    /** Asks for a password reset and returns the token that "was emailed". */
    private String forgotPasswordAndCatchToken() throws Exception {
        postJson("/api/auth/forgot-password", "{\"email\":\"" + email + "\"}").andExpect(status().isOk());
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(eq(email), eq(username), token.capture());
        return token.getValue();
    }

    // ---------- register ----------

    @Test
    void registerAsksToCheckEmail_andGivesNoLoginToken() throws Exception {
        register(STRONG_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Check your email to verify your account"))
                .andExpect(jsonPath("$.token").doesNotExist());

        assertFalse(userRepository.findByUsername(username).orElseThrow().isEmailVerified());
    }

    @Test
    void registerWithWeakPasswordShowsTheErrorOnThePasswordField() throws Exception {
        register("password")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.password").exists());
        assertTrue(userRepository.findByUsername(username).isEmpty());
    }

    // ---------- login is blocked until verified ----------

    @Test
    void unverifiedUserCannotLogIn() throws Exception {
        registerAndCatchToken();

        login(STRONG_PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void wrongPasswordStillGives401() throws Exception {
        saveUser(true);
        login("Wr0ng!Password").andExpect(status().isUnauthorized());
    }

    @Test
    void userCanLogInAfterVerifyingEmail() throws Exception {
        String token = registerAndCatchToken();

        verifyEmail(token).andExpect(status().isOk());

        login(STRONG_PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());
    }

    // ---------- verification token rules ----------

    @Test
    void verificationTokenIsStoredOnlyAsAHash() throws Exception {
        String rawToken = registerAndCatchToken();

        assertEquals(43, rawToken.length());   // 32 random bytes, written as text
        AuthToken stored = tokenRepository.findByTokenHashAndPurpose(
                TokenService.hash(rawToken), TokenPurpose.EMAIL_VERIFICATION).orElseThrow();
        assertEquals(64, stored.getTokenHash().length());      // SHA-256 as hex
        assertNotEquals(rawToken, stored.getTokenHash());      // the raw token is not stored
    }

    @Test
    void verificationTokenIsValidFor24Hours_andResetTokenFor30Minutes() throws Exception {
        String verifyToken = registerAndCatchToken();
        LocalDateTime verifyExpiry = tokenRepository.findByTokenHashAndPurpose(
                TokenService.hash(verifyToken), TokenPurpose.EMAIL_VERIFICATION).orElseThrow().getExpiresAt();
        assertWithin(verifyExpiry, Duration.ofHours(24));

        String resetToken = forgotPasswordAndCatchToken();
        LocalDateTime resetExpiry = tokenRepository.findByTokenHashAndPurpose(
                TokenService.hash(resetToken), TokenPurpose.PASSWORD_RESET).orElseThrow().getExpiresAt();
        assertWithin(resetExpiry, Duration.ofMinutes(30));
    }

    private void assertWithin(LocalDateTime expiry, Duration expected) {
        Duration fromNow = Duration.between(LocalDateTime.now(), expiry);
        assertTrue(fromNow.compareTo(expected.minusMinutes(1)) > 0 && fromNow.compareTo(expected) <= 0,
                "expected about " + expected + " but was " + fromNow);
    }

    @Test
    void verificationTokenWorksOnlyOnce() throws Exception {
        String token = registerAndCatchToken();

        verifyEmail(token).andExpect(status().isOk());
        verifyEmail(token).andExpect(status().isBadRequest());   // already used
    }

    @Test
    void expiredVerificationTokenIsRejected() throws Exception {
        User user = saveUser(false);
        String token = saveToken(user, TokenPurpose.EMAIL_VERIFICATION, LocalDateTime.now().minusMinutes(1));

        verifyEmail(token).andExpect(status().isBadRequest());
        assertFalse(userRepository.findById(user.getId()).orElseThrow().isEmailVerified());
    }

    @Test
    void unknownVerificationTokenIsRejected() throws Exception {
        verifyEmail("this-token-does-not-exist").andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/auth/verify-email")).andExpect(status().isBadRequest());   // no token at all
    }

    @Test
    void resendVerificationSendsANewLinkOnlyToUnverifiedUsers() throws Exception {
        saveUser(false);
        postJson("/api/auth/resend-verification", "{\"email\":\"" + email + "\"}").andExpect(status().isOk());
        verify(emailService).sendVerificationEmail(eq(email), eq(username), any());
    }

    @Test
    void resendVerificationForVerifiedOrUnknownEmailGivesTheSameAnswerAndSendsNothing() throws Exception {
        saveUser(true);
        String unknownEmail = "nobody_" + UUID.randomUUID() + "@example.test";

        String forVerified = postJson("/api/auth/resend-verification", "{\"email\":\"" + email + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String forUnknown = postJson("/api/auth/resend-verification", "{\"email\":\"" + unknownEmail + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(forVerified, forUnknown);
        verify(emailService, never()).sendVerificationEmail(any(), any(), any());
    }

    // ---------- forgot password ----------

    @Test
    void forgotPasswordGivesTheSameAnswerForKnownAndUnknownEmails() throws Exception {
        saveUser(true);
        String unknownEmail = "nobody_" + UUID.randomUUID() + "@example.test";

        String forKnown = postJson("/api/auth/forgot-password", "{\"email\":\"" + email + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String forUnknown = postJson("/api/auth/forgot-password", "{\"email\":\"" + unknownEmail + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertEquals(forKnown, forUnknown);                                     // nothing gives the account away
        verify(emailService).sendPasswordResetEmail(eq(email), eq(username), any());              // sent to the real user
        verify(emailService, never()).sendPasswordResetEmail(eq(unknownEmail), any(), any());     // not to a stranger
    }

    // ---------- reset password ----------

    @Test
    void resetPasswordWithValidTokenChangesThePassword() throws Exception {
        saveUser(true);
        String token = forgotPasswordAndCatchToken();

        resetPassword(token, NEW_PASSWORD).andExpect(status().isOk());

        login(NEW_PASSWORD).andExpect(status().isOk());
        login(STRONG_PASSWORD).andExpect(status().isUnauthorized());   // the old password no longer works
    }

    @Test
    void resetTokenWorksOnlyOnce() throws Exception {
        saveUser(true);
        String token = forgotPasswordAndCatchToken();

        resetPassword(token, NEW_PASSWORD).andExpect(status().isOk());
        resetPassword(token, "An0ther!Password").andExpect(status().isBadRequest());

        login(NEW_PASSWORD).andExpect(status().isOk());   // the second attempt changed nothing
    }

    @Test
    void expiredResetTokenIsRejected() throws Exception {
        User user = saveUser(true);
        String token = saveToken(user, TokenPurpose.PASSWORD_RESET, LocalDateTime.now().minusMinutes(1));

        resetPassword(token, NEW_PASSWORD).andExpect(status().isBadRequest());
        login(STRONG_PASSWORD).andExpect(status().isOk());   // password unchanged
    }

    @Test
    void unknownResetTokenIsRejected() throws Exception {
        saveUser(true);
        resetPassword("this-token-does-not-exist", NEW_PASSWORD).andExpect(status().isBadRequest());
    }

    @Test
    void weakNewPasswordIsRejectedWithAFieldError_andDoesNotUseUpTheToken() throws Exception {
        saveUser(true);
        String token = forgotPasswordAndCatchToken();

        resetPassword(token, "weak")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.newPassword").exists());

        resetPassword(token, NEW_PASSWORD).andExpect(status().isOk());   // the same link still works
    }

    @Test
    void aVerificationTokenCannotBeUsedToResetAPassword() throws Exception {
        User user = saveUser(true);
        String verificationToken = saveToken(user, TokenPurpose.EMAIL_VERIFICATION, LocalDateTime.now().plusHours(1));

        resetPassword(verificationToken, NEW_PASSWORD).andExpect(status().isBadRequest());
    }
}
