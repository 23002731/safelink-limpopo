/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.controller;

/**
 *
 * @author matha
 */

import com.safelink.safelink_limpopo.dto.AuthResponse;
import com.safelink.safelink_limpopo.dto.EmailRequest;
import com.safelink.safelink_limpopo.dto.LoginRequest;
import com.safelink.safelink_limpopo.dto.RegisterRequest;
import com.safelink.safelink_limpopo.dto.ResetPasswordRequest;
import com.safelink.safelink_limpopo.entity.AuthToken;
import com.safelink.safelink_limpopo.entity.TokenPurpose;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.JwtUtil;
import com.safelink.safelink_limpopo.service.EmailService;
import com.safelink.safelink_limpopo.service.TokenService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")

public class AuthController {

    // These answers are the SAME whether or not the email address is registered,
    // so nobody can use them to find out who has an account.
    private static final String FORGOT_PASSWORD_ANSWER =
            "If that email address is registered, we have sent a link to reset your password.";
    private static final String RESEND_VERIFICATION_ANSWER =
            "If that email address is registered and not yet verified, we have sent a new verification link.";

     @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private com.safelink.safelink_limpopo.security.CustomUserDetailsService userDetailsService;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private EmailService emailService;

    // Small helper: {"message": "..."} or {"error": "..."}
    private static Map<String, String> body(String key, String text) {
        Map<String, String> map = new HashMap<>();
        map.put(key, text);
        return map;
    }

    @PostMapping("/register")
    @Transactional
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            return ResponseEntity.badRequest().body(body("username", "This username is already taken"));
        }
        if (userRepository.existsByEmailIgnoreCase(request.getEmail())) {
            return ResponseEntity.badRequest().body(body("email", "This email is already registered"));
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        // emailVerified is false for a new user: they cannot log in until they click the emailed link
        userRepository.save(user);

        String token = tokenService.createToken(user, TokenPurpose.EMAIL_VERIFICATION);
        emailService.sendVerificationEmail(user.getEmail(), user.getUsername(), token);

        // No login token here any more - the user must verify their email first.
        return ResponseEntity.ok(body("message", "Check your email to verify your account"));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
            );
        } catch (DisabledException e) {
            // The account was deactivated by an administrator. Spring checks this BEFORE the password,
            // so we only say so when the password is right (otherwise the answer would tell anyone
            // that this username exists and is switched off).
            User user = userRepository.findByUsername(request.getUsername()).orElse(null);
            if (user != null && passwordEncoder.matches(request.getPassword(), user.getPassword())) {
                Map<String, String> error = body("error",
                        "This account has been deactivated. Please contact an administrator.");
                error.put("code", "ACCOUNT_DEACTIVATED");
                return ResponseEntity.status(403).body(error);
            }
            return ResponseEntity.status(401).body(body("error", "Invalid username or password"));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(body("error", "Invalid username or password"));
        }

        User user = userRepository.findByUsername(request.getUsername()).orElseThrow();

        // The password was right, but the email has not been verified yet
        if (!user.isEmailVerified()) {
            Map<String, String> error = body("error",
                    "Please verify your email address before logging in. Check your inbox for the link.");
            error.put("code", "EMAIL_NOT_VERIFIED");
            return ResponseEntity.status(403).body(error);
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(request.getUsername());
        String token = jwtUtil.generateToken(userDetails);

        return ResponseEntity.ok(new AuthResponse(token, user.getUsername(), user.getRole().name()));
    }

    // ---------- Email verification ----------

    // The user clicks the link in the email. The link opens the frontend page, which calls this.
    @GetMapping("/verify-email")
    @Transactional
    public ResponseEntity<?> verifyEmail(@RequestParam(required = false) String token) {
        Optional<AuthToken> found = tokenService.findValid(token, TokenPurpose.EMAIL_VERIFICATION);
        if (found.isEmpty()) {
            return ResponseEntity.badRequest().body(body("error",
                    "This verification link is not valid or has expired. Please ask for a new one."));
        }

        AuthToken authToken = found.get();
        User user = authToken.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        tokenService.markUsed(authToken);   // single use

        return ResponseEntity.ok(body("message", "Your email is verified. You can now log in."));
    }

    // Sends a new verification link. Always gives the same answer.
    @PostMapping("/resend-verification")
    public ResponseEntity<?> resendVerification(@Valid @RequestBody EmailRequest request) {
        userRepository.findFirstByEmailIgnoreCase(request.getEmail())
                .filter(user -> !user.isEmailVerified())
                .ifPresent(user -> {
                    String token = tokenService.createToken(user, TokenPurpose.EMAIL_VERIFICATION);
                    emailService.sendVerificationEmail(user.getEmail(), user.getUsername(), token);
                });
        return ResponseEntity.ok(body("message", RESEND_VERIFICATION_ANSWER));
    }

    // ---------- Forgot / reset password ----------

    // Step 1: the user asks for a reset link. Always gives the same answer.
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody EmailRequest request) {
        userRepository.findFirstByEmailIgnoreCase(request.getEmail())
                .ifPresent(user -> {
                    String token = tokenService.createToken(user, TokenPurpose.PASSWORD_RESET);
                    emailService.sendPasswordResetEmail(user.getEmail(), user.getUsername(), token);
                });
        return ResponseEntity.ok(body("message", FORGOT_PASSWORD_ANSWER));
    }

    // Step 2: the user sends the token from the email and a new password.
    // (@Valid checks the password rule first, so a weak password does NOT use up the token.)
    @PostMapping("/reset-password")
    @Transactional
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        Optional<AuthToken> found = tokenService.findValid(request.getToken(), TokenPurpose.PASSWORD_RESET);
        if (found.isEmpty()) {
            return ResponseEntity.badRequest().body(body("error",
                    "This reset link is not valid or has expired. Please ask for a new one."));
        }

        AuthToken authToken = found.get();
        User user = authToken.getUser();
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        tokenService.markUsed(authToken);   // single use

        return ResponseEntity.ok(body("message", "Your password has been changed. You can now log in."));
    }
}
