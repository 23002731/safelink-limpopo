package com.safelink.safelink_limpopo.service;

import com.safelink.safelink_limpopo.dto.NotifyResponse;
import com.safelink.safelink_limpopo.entity.AuditAction;
import com.safelink.safelink_limpopo.entity.SosEvent;
import com.safelink.safelink_limpopo.entity.TrustedContact;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.SosEventRepository;
import com.safelink.safelink_limpopo.repository.TrustedContactRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * The SOS and "Share my location" logic.
 *
 * SAFETY RULE: SOS emails the user's trusted contacts ONLY. Nothing here contacts the
 * police or an ambulance, and no message or answer may say that help is on the way.
 */
@Service
public class SosService {

    private static final ZoneId SOUTH_AFRICA = ZoneId.of("Africa/Johannesburg");
    private static final String CALL_NOW = "Please call 10111 or 112 now.";

    @Autowired
    private TrustedContactRepository contactRepository;

    @Autowired
    private SosEventRepository sosEventRepository;

    @Autowired
    private EmailService emailService;

    @Autowired
    private AuditService auditService;

    // How many SOS one user may send per hour (app.sos.max-per-hour in application.properties)
    @Value("${app.sos.max-per-hour:3}")
    private int maxPerHour;

    /** Emails every trusted contact of the user. latitude/longitude are both given, or both null. */
    public NotifyResponse sendSos(User user, Double latitude, Double longitude, String message) {
        if ((latitude == null) != (longitude == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send both latitude and longitude, or neither.");
        }
        LocalDateTime now = LocalDateTime.now(SOUTH_AFRICA);

        // The limit: a few SOS per hour (stops accidents and misuse)
        if (sosEventRepository.countByUserAndCreatedAtAfter(user, now.minusHours(1)) >= maxPerHour) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "You have already sent " + maxPerHour + " SOS messages in the last hour. " + CALL_NOW);
        }

        List<TrustedContact> contacts = contactRepository.findByUserOrderByIdAsc(user);
        if (contacts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You have no trusted contacts yet, so nobody was emailed. Add one on the Trusted contacts page. " + CALL_NOW);
        }

        boolean withLocation = latitude != null;
        String mapLink = withLocation ? mapLink(latitude, longitude) : null;
        String cleanMessage = (message == null || message.isBlank()) ? null : message.trim();

        NotifyResponse result = emailAll(contacts, c ->
                emailService.sendSosEmail(c.getEmail(), c.getName(), user.getUsername(), now, cleanMessage, mapLink),
                withLocation);
        if (result.emailed().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "We could not email any of your trusted contacts. Try to reach them another way. " + CALL_NOW);
        }

        // Keep a record (time, how many were emailed, and the location only if it was shared)
        SosEvent saved = sosEventRepository.save(new SosEvent(user, now, result.emailed().size(), latitude, longitude));

        // Audit trail: only a count and yes/no. No contact details and no coordinates go into the log.
        auditService.log(user, AuditAction.SOS_SENT, "SOS", saved.getId(),
                "Emailed " + result.emailed().size() + " contact(s); location " + (withLocation ? "shared" : "not shared"));
        return result;
    }

    /** One-time: emails the chosen contacts a map link. Nothing is stored. */
    public NotifyResponse shareLocation(User user, double latitude, double longitude, List<Long> contactIds) {
        List<Long> distinctIds = contactIds.stream().distinct().toList();
        // findByIdInAndUser only finds contacts that belong to this user
        List<TrustedContact> contacts = contactRepository.findByIdInAndUser(distinctIds, user);
        if (contacts.size() != distinctIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found");
        }

        LocalDateTime now = LocalDateTime.now(SOUTH_AFRICA);
        String mapLink = mapLink(latitude, longitude);
        NotifyResponse result = emailAll(contacts, c ->
                emailService.sendLocationEmail(c.getEmail(), c.getName(), user.getUsername(), now, mapLink),
                true);
        if (result.emailed().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "We could not email your location to anyone.");
        }
        return result;
    }

    public List<SosEvent> history(User user) {
        return sosEventRepository.findByUserOrderByCreatedAtDesc(user);
    }

    /**
     * Deletes the user's SOS history. The "few SOS per hour" limit still needs the last hour,
     * so those records are kept (otherwise deleting the history would switch the limit off),
     * but their location is removed straight away.
     */
    @Transactional
    public void deleteHistory(User user) {
        LocalDateTime cutoff = LocalDateTime.now(SOUTH_AFRICA).minusHours(1);
        for (SosEvent event : sosEventRepository.findByUserOrderByCreatedAtDesc(user)) {
            if (event.getCreatedAt().isAfter(cutoff)) {
                event.clearLocation();
                sosEventRepository.save(event);
            } else {
                sosEventRepository.delete(event);
            }
        }
    }

    // Starts one email per contact (they are sent at the same time), then waits for each answer.
    private NotifyResponse emailAll(List<TrustedContact> contacts,
                                    Function<TrustedContact, CompletableFuture<Boolean>> send,
                                    boolean locationShared) {
        List<CompletableFuture<Boolean>> futures = contacts.stream().map(send).toList();
        List<String> emailed = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (int i = 0; i < contacts.size(); i++) {
            boolean sent;
            try {
                sent = futures.get(i).get(30, TimeUnit.SECONDS);
            } catch (Exception e) {
                sent = false;   // an error or a time-out counts as "not sent"
            }
            (sent ? emailed : failed).add(contacts.get(i).getName());
        }
        return new NotifyResponse(emailed, failed, locationShared);
    }

    // Locale.ROOT = always a "." as the decimal point, and never 1.0E-5 style numbers
    private static String mapLink(double latitude, double longitude) {
        return String.format(Locale.ROOT, "https://www.google.com/maps?q=%.6f,%.6f", latitude, longitude);
    }
}
