package com.safelink.safelink_limpopo;

import com.safelink.safelink_limpopo.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Checks the WORDS of the SOS emails. No Spring, no database.
 * The mail sender is a mock, so no real email is ever sent.
 * The safety rule: SOS notifies trusted contacts only, so the text must never say the police or an
 * ambulance were contacted, or that help is on the way.
 */
class SosEmailTextTest {

    private EmailService emailService;
    private JavaMailSender mailSender;

    @BeforeEach
    void setUp() {
        emailService = new EmailService();
        mailSender = mock(JavaMailSender.class);
        ReflectionTestUtils.setField(emailService, "mailSender", mailSender);
        ReflectionTestUtils.setField(emailService, "baseUrl", "http://localhost:5173");
        ReflectionTestUtils.setField(emailService, "from", "");
    }

    private SimpleMailMessage capture() {
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        return message.getValue();
    }

    private static void assertNoFalsePromises(String text) {
        String lower = text.toLowerCase();
        for (String promise : new String[]{"on the way", "on its way", "help is coming", "help is on", "has been called",
                "have been called", "have been notified", "has been notified", "police are coming"}) {
            assertFalse(lower.contains(promise), "The email must not say: " + promise);
        }
    }

    @Test
    void sosEmailWithLocationHasTheDetailsAndTheCallNowAdvice() throws Exception {
        boolean sent = emailService.sendSosEmail("friend@example.test", "Friend", "Thandi",
                LocalDateTime.of(2026, 9, 28, 14, 32), "Please call me",
                "https://www.google.com/maps?q=-23.900000,29.400000").get();

        assertTrue(sent);
        SimpleMailMessage mail = capture();
        assertEquals("friend@example.test", mail.getTo()[0]);
        assertTrue(mail.getSubject().contains("Thandi"));

        String text = mail.getText();
        assertTrue(text.contains("Thandi"));                                  // who sent it
        assertTrue(text.contains("28 Sep 2026, 14:32"));                      // the time
        assertTrue(text.contains("Please call me"));                          // the message
        assertTrue(text.contains("https://www.google.com/maps?q=-23.900000,29.400000"));   // the map link
        assertTrue(text.contains("10111") && text.contains("112"));
        assertNoFalsePromises(text);
    }

    @Test
    void sosEmailWithoutLocationSaysSoAndHasNoMapLink() throws Exception {
        emailService.sendSosEmail("friend@example.test", "Friend", "Thandi", LocalDateTime.now(), null, null).get();

        String text = capture().getText();
        assertTrue(text.contains("Location: not shared"));
        assertFalse(text.contains("google.com/maps"));
        assertFalse(text.contains("Message from"));
        assertNoFalsePromises(text);
    }

    @Test
    void aFailingMailServerIsReportedAsNotSent() throws Exception {
        org.mockito.Mockito.doThrow(new org.springframework.mail.MailSendException("server down"))
                .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        assertFalse(emailService.sendSosEmail("friend@example.test", "Friend", "Thandi",
                LocalDateTime.now(), null, null).get());
    }

    @Test
    void aNameCannotAddExtraEmailHeadersToTheSubject() throws Exception {
        emailService.sendSosEmail("friend@example.test", "Friend", "Thandi\r\nBcc: someone@evil.test",
                LocalDateTime.now(), null, null).get();

        String subject = capture().getSubject();
        assertFalse(subject.contains("\r") || subject.contains("\n"));
    }

    @Test
    void contactAddedEmailNamesTheUserAndHasARemoveLink() {
        emailService.sendContactAddedEmail("friend@example.test", "Friend", "Thandi", "abc123");

        SimpleMailMessage mail = capture();
        assertEquals("Thandi added you as a trusted contact on SafeLink Limpopo", mail.getSubject());
        assertTrue(mail.getText().contains("http://localhost:5173/remove-contact?token=abc123"));
    }

    @Test
    void shareLocationEmailHasTheMapLink() throws Exception {
        emailService.sendLocationEmail("friend@example.test", "Friend", "Thandi", LocalDateTime.now(),
                "https://www.google.com/maps?q=-23.900000,29.400000").get();

        String text = capture().getText();
        assertTrue(text.contains("https://www.google.com/maps?q=-23.900000,29.400000"));
        assertTrue(text.contains("one-time"));
    }
}
