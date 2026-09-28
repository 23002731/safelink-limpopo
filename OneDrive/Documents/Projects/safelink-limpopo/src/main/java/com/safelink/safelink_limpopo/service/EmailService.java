package com.safelink.safelink_limpopo.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends the verification and password-reset emails.
 *
 * If the mail settings (MAIL_HOST ...) are NOT set there is no JavaMailSender, and
 * we do not fail: we log the link instead so you can still develop and test.
 *
 * @Async = the email is sent in the background, so the API answers at the same speed
 * whether or not an email address exists (this stops people probing for registered emails).
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    // null when MAIL_HOST is not set (see MailConfig)
    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.mail.from:}")
    private String from;

    @Async
    public void sendVerificationEmail(String toEmail, String username, String rawToken) {
        String link = link("/verify-email", rawToken);
        send(toEmail, "Verify your SafeLink Limpopo email",
                "Hello " + username + ",\n\n"
                + "Please confirm your email address to finish creating your SafeLink Limpopo account:\n\n"
                + link + "\n\n"
                + "This link works for 24 hours and can be used once.\n"
                + "If you did not create an account, you can ignore this email.", link);
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String username, String rawToken) {
        String link = link("/reset-password", rawToken);
        send(toEmail, "Reset your SafeLink Limpopo password",
                "Hello " + username + ",\n\n"
                + "We received a request to reset your password. To choose a new one, open this link:\n\n"
                + link + "\n\n"
                + "This link works for 30 minutes and can be used once.\n"
                + "If you did not ask for this, you can ignore this email. Your password has not changed.", link);
    }

    // The link points to the FRONTEND page, which then calls the backend.
    private String link(String path, String rawToken) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + path + "?token=" + rawToken;
    }

    private void send(String to, String subject, String text, String link) {
        if (mailSender == null) {
            // Development mode: no mail server configured. (Only the link is logged - never a password.)
            log.info("DEV ONLY - would be emailed to {}: \"{}\" -> {}", to, subject, link);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            if (!from.isBlank()) {
                message.setFrom(from);
            }
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mailSender.send(message);
        } catch (MailException e) {
            // Do not log the message text - it contains the secret link.
            log.error("Could not send email \"{}\": {}", subject, e.getMessage());
        }
    }
}
