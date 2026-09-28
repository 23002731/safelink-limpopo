package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.entity.AuthToken;
import com.safelink.safelink_limpopo.entity.TokenPurpose;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.AuthTokenRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Creates and checks the one-time tokens that are emailed to users.
 *
 *  - The token is 32 random bytes (unguessable), sent to the user as text.
 *  - Only its SHA-256 hash is stored in the database.
 *  - A token expires (24 hours for email verification, 30 minutes for password reset)
 *    and can be used only once.
 */
@Service
public class TokenService {

    public static final Duration VERIFY_VALID_FOR = Duration.ofHours(24);
    public static final Duration RESET_VALID_FOR = Duration.ofMinutes(30);

    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private AuthTokenRepository tokenRepository;

    /** Makes a new token for the user and returns the RAW token (to be emailed, never stored). */
    @Transactional
    public String createToken(User user, TokenPurpose purpose) {
        // Older unused links of the same kind stop working
        tokenRepository.deleteByUserAndPurposeAndUsedFalse(user, purpose);

        String rawToken = newRawToken();

        Duration validFor = (purpose == TokenPurpose.EMAIL_VERIFICATION) ? VERIFY_VALID_FOR : RESET_VALID_FOR;
        tokenRepository.save(new AuthToken(user, hash(rawToken), purpose, LocalDateTime.now().plus(validFor)));
        return rawToken;
    }

    /** Finds the token if it exists, is for this purpose, is not used and has not expired. */
    public Optional<AuthToken> findValid(String rawToken, TokenPurpose purpose) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        return tokenRepository.findByTokenHashAndPurpose(hash(rawToken.trim()), purpose)
                .filter(t -> !t.isUsed())
                .filter(t -> t.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    /** Single use: after this the same link no longer works. */
    @Transactional
    public void markUsed(AuthToken token) {
        token.setUsed(true);
        tokenRepository.save(token);
    }

    /** A new unguessable token: 32 random bytes written as text. (Also used for the contact "remove me" link.) */
    public static String newRawToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 of the token, as 64 hex characters. */
    public static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
