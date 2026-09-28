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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Sends the verification, password-reset, trusted-contact and SOS emails.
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

    // Development only, false by default: may the log show the email links? (see application.properties)
    @Value("${safelink.dev.show-links:false}")
    private boolean showLinks;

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

    // ---------- Trusted contacts and SOS ----------

    /** Tells a new trusted contact who added them, and gives them a link to remove themselves. */
    @Async
    public void sendContactAddedEmail(String toEmail, String contactName, String ownerName, String rawToken) {
        String link = link("/remove-contact", rawToken);
        send(toEmail, ownerName + " added you as a trusted contact on SafeLink Limpopo",
                "Hello " + contactName + ",\n\n"
                + ownerName + " added you as a trusted contact on SafeLink Limpopo.\n\n"
                + "What this means: if " + ownerName + " presses the SOS button, or chooses to share their location, "
                + "SafeLink will email you a message (and a map link) so you can check on them.\n"
                + "SafeLink does not track anyone. It does not contact the police or an ambulance.\n\n"
                + "You do not need to do anything. If you do NOT want to be a trusted contact, "
                + "open this link to remove yourself:\n\n"
                + link, link);
    }

    /**
     * The SOS email. Returns a future that is true if the email was sent, so the caller can tell
     * the user exactly who was reached. (Runs in the background, one email per contact at the same time.)
     * The text must NEVER say the police or an ambulance were called, or that help is on the way.
     */
    @Async
    public CompletableFuture<Boolean> sendSosEmail(String toEmail, String contactName, String senderName,
                                                   LocalDateTime sentAt, String message, String mapLink) {
        String text = "Hello " + contactName + ",\n\n"
                + senderName + " pressed the SOS button in SafeLink Limpopo and chose to notify you.\n\n"
                + "Time: " + formatTime(sentAt) + "\n"
                + (message == null ? "" : "Message from " + senderName + ": " + message + "\n")
                + (mapLink == null ? "Location: not shared\n" : "Location: " + mapLink + "\n")
                + "\nPlease try to contact " + senderName + " now.\n\n"
                + "This email went to " + senderName + "'s trusted contacts only. SafeLink did NOT contact "
                + "the police or an ambulance. If you think " + senderName + " is in danger, call 10111 or 112.";
        return CompletableFuture.completedFuture(
                send(toEmail, "SOS from " + senderName + " - SafeLink Limpopo", text,
                        mapLink == null ? "(no location shared)" : mapLink));
    }

    /** The one-time "Share my location" email. Same idea as the SOS email, but calmer. */
    @Async
    public CompletableFuture<Boolean> sendLocationEmail(String toEmail, String contactName, String senderName,
                                                        LocalDateTime sentAt, String mapLink) {
        String text = "Hello " + contactName + ",\n\n"
                + senderName + " chose to share their location with you using SafeLink Limpopo.\n\n"
                + "Time: " + formatTime(sentAt) + "\n"
                + "Location: " + mapLink + "\n\n"
                + "This is a one-time message. SafeLink does not follow " + senderName + " and does not know where they go next.";
        return CompletableFuture.completedFuture(
                send(toEmail, senderName + " shared their location - SafeLink Limpopo", text, mapLink));
    }

    // Times are shown in South African time
    private static String formatTime(LocalDateTime time) {
        return time.format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)) + " (South Africa time)";
    }

    // The link points to the FRONTEND page, which then calls the backend.
    private String link(String path, String rawToken) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return base + path + "?token=" + rawToken;
    }

    /** Sends the email. Returns true if it was sent (or, in development mode, logged). */
    private boolean send(String to, String subject, String text, String link) {
        // A name typed by a user ends up in some subjects: never let it add extra email headers
        subject = subject.replaceAll("[\\r\\n]+", " ");
        if (mailSender == null) {
            // Development mode: no mail server configured. The link holds a secret token, so it is
            // only logged when safelink.dev.show-links is true. A password is never logged.
            if (showLinks) {
                log.info("DEV ONLY - would be emailed to {}: \"{}\" -> {}", to, subject, link);
            } else {
                log.info("DEV ONLY - no mail server set, email \"{}\" was not sent (link hidden)", subject);
            }
            return true;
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
            return true;
        } catch (MailException e) {
            // Do not log the message text - it contains the secret link.
            log.error("Could not send email \"{}\": {}", subject, e.getMessage());
            return false;
        }
    }
}
