package com.safelink.safelink_limpopo;

import com.jayway.jsonpath.JsonPath;
import com.safelink.safelink_limpopo.entity.SosEvent;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.SosEventRepository;
import com.safelink.safelink_limpopo.repository.TrustedContactRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.CustomUserDetailsService;
import com.safelink.safelink_limpopo.security.JwtUtil;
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

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests trusted contacts, SOS and Share my location.
 *
 * - @Transactional: every test is rolled back, so NO test data is left in the database.
 * - @MockitoBean EmailService: replaces the real email sender, so NO real email can be sent.
 *   The mock says "sent" for every email, and we check WHO it was asked to email.
 * - Every user and contact uses a unique random name/email.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ContactsAndSosTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private TrustedContactRepository contactRepository;
    @Autowired private SosEventRepository sosEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CustomUserDetailsService userDetailsService;

    @MockitoBean private EmailService emailService;

    private User userA;
    private User userB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        userA = saveUser();
        userB = saveUser();
        tokenA = tokenFor(userA);
        tokenB = tokenFor(userB);

        // By default the (mock) email service says "sent" for every SOS / location email
        when(emailService.sendSosEmail(any(), any(), any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(true));
        when(emailService.sendLocationEmail(any(), any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(true));
    }

    // ---------- helpers ----------

    private User saveUser() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername("test_" + unique);
        user.setEmail("test_" + unique + "@example.test");
        user.setPassword(passwordEncoder.encode("Str0ng!Pass"));
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        return jwtUtil.generateToken(userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private static String uniqueEmail() {
        return "contact_" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
    }

    private static String contactJson(String name, String phone, String email) {
        return "{\"name\":\"" + name + "\",\"relationship\":\"FRIEND\",\"phone\":\"" + phone
                + "\",\"email\":\"" + email + "\"}";
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String token, String json) throws Exception {
        request.contentType(MediaType.APPLICATION_JSON);
        if (json != null) request.content(json);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mockMvc.perform(request);
    }

    /** Adds a contact for the user behind `token`, and returns its id. */
    private long addContact(String token, String name, String email) throws Exception {
        String body = send(post("/api/contacts"), token, contactJson(name, "082 123 4567", email))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions sos(String token, String json) throws Exception {
        return send(post("/api/sos"), token, json);
    }

    // ---------- trusted contacts: ownership (user A cannot touch user B) ----------

    @Test
    void userCannotReadChangeOrDeleteAnotherUsersContact() throws Exception {
        long id = addContact(tokenA, "Alice Friend", uniqueEmail());

        // User B tries everything on user A's contact: always "not found"
        send(get("/api/contacts/" + id), tokenB, null).andExpect(status().isNotFound());
        send(put("/api/contacts/" + id), tokenB, contactJson("Hacked", "082 123 4567", uniqueEmail()))
                .andExpect(status().isNotFound());
        send(delete("/api/contacts/" + id), tokenB, null).andExpect(status().isNotFound());

        // User B's own list does not contain it
        send(get("/api/contacts"), tokenB, null).andExpect(jsonPath("$.length()").value(0));

        // User A's contact is unchanged and still there
        send(get("/api/contacts/" + id), tokenA, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alice Friend"));
    }

    @Test
    void userOnlySeesTheirOwnContactsInTheList() throws Exception {
        addContact(tokenA, "For A", uniqueEmail());
        addContact(tokenB, "For B", uniqueEmail());

        send(get("/api/contacts"), tokenA, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("For A"));
    }

    @Test
    void contactEndpointsNeedALogin() throws Exception {
        send(get("/api/contacts"), null, null).andExpect(status().is4xxClientError());
        send(post("/api/contacts"), null, contactJson("X", "082 123 4567", uniqueEmail()))
                .andExpect(status().is4xxClientError());
        send(post("/api/sos"), null, "{}").andExpect(status().is4xxClientError());
    }

    @Test
    void ownerCanUpdateAndDeleteTheirContact() throws Exception {
        long id = addContact(tokenA, "Old Name", uniqueEmail());

        send(put("/api/contacts/" + id), tokenA, contactJson("New Name", "0731234567", "same@example.test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("New Name"))
                .andExpect(jsonPath("$.phone").value("+27731234567"));

        send(delete("/api/contacts/" + id), tokenA, null).andExpect(status().isOk());
        send(get("/api/contacts/" + id), tokenA, null).andExpect(status().isNotFound());
    }

    // ---------- trusted contacts: validation ----------

    @Test
    void invalidPhoneNumbersAreRejectedWithAFieldError() throws Exception {
        // not a cell number / wrong length / foreign / toll-free / letters
        for (String bad : new String[]{"12345", "0821234", "+1 555 123 4567", "0800 428 428", "abc", "0821234567890"}) {
            send(post("/api/contacts"), tokenA, contactJson("Bad Phone", bad, uniqueEmail()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.phone").exists());
        }
        assertEquals(0, contactRepository.countByUser(userA));
    }

    @Test
    void validPhoneNumbersAreStoredInInternationalForm() throws Exception {
        for (String good : new String[]{"082 123 4567", "0821234567", "+27 82 123 4567", "27821234567", "082-123-4567"}) {
            send(post("/api/contacts"), tokenB, contactJson("Good Phone", good, uniqueEmail()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.phone").value("+27821234567"));
            contactRepository.deleteAll(contactRepository.findByUserOrderByIdAsc(userB));   // stay under the limit of 5
        }
    }

    @Test
    void nameAndEmailAreRequired_andEmailMustBeValid() throws Exception {
        send(post("/api/contacts"), tokenA, contactJson("", "082 123 4567", "not-an-email"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.name").exists())
                .andExpect(jsonPath("$.email").exists());
    }

    @Test
    void userCanHaveAtMostFiveContacts() throws Exception {
        for (int i = 1; i <= 5; i++) {
            addContact(tokenA, "Contact " + i, uniqueEmail());
        }
        send(post("/api/contacts"), tokenA, contactJson("Sixth", "082 123 4567", uniqueEmail()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
        assertEquals(5, contactRepository.countByUser(userA));
    }

    // ---------- the email sent to a new contact, and the "remove me" link ----------

    @Test
    void newContactIsEmailedWithARemoveLinkThatWorksOnce() throws Exception {
        String contactEmail = uniqueEmail();
        addContact(tokenA, "Carol", contactEmail);

        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendContactAddedEmail(eq(contactEmail), eq("Carol"), eq(userA.getUsername()), rawToken.capture());

        // Only the hash is stored, never the token itself
        assertTrue(contactRepository.findByRemoveTokenHash(rawToken.getValue()).isEmpty());
        assertTrue(contactRepository.findByRemoveTokenHash(TokenService.hash(rawToken.getValue())).isPresent());

        // The contact (not logged in) clicks the link: they are removed
        send(post("/api/contacts/remove-me?token=" + rawToken.getValue()), null, null).andExpect(status().isOk());
        assertEquals(0, contactRepository.countByUser(userA));

        // The same link again does nothing
        send(post("/api/contacts/remove-me?token=" + rawToken.getValue()), null, null).andExpect(status().isBadRequest());
    }

    @Test
    void removeLinkWithAnUnknownOrMissingTokenIsRejected() throws Exception {
        addContact(tokenA, "Dave", uniqueEmail());
        send(post("/api/contacts/remove-me?token=not-a-real-token"), null, null).andExpect(status().isBadRequest());
        send(post("/api/contacts/remove-me"), null, null).andExpect(status().isBadRequest());
        assertEquals(1, contactRepository.countByUser(userA));
    }

    // ---------- SOS ----------

    @Test
    void sosWithoutLocationEmailsEveryContactAndStoresAnEvent() throws Exception {
        String email1 = uniqueEmail();
        String email2 = uniqueEmail();
        addContact(tokenA, "First", email1);
        addContact(tokenA, "Second", email2);

        sos(tokenA, "{\"message\":\"Please call me\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailed.length()").value(2))
                .andExpect(jsonPath("$.failed.length()").value(0))
                .andExpect(jsonPath("$.locationShared").value(false));

        // No map link (null) was put in the emails
        verify(emailService).sendSosEmail(eq(email1), eq("First"), eq(userA.getUsername()), any(), eq("Please call me"), eq(null));
        verify(emailService).sendSosEmail(eq(email2), eq("Second"), eq(userA.getUsername()), any(), eq("Please call me"), eq(null));

        SosEvent event = sosEventRepository.findByUserOrderByCreatedAtDesc(userA).get(0);
        assertEquals(2, event.getNumberSent());
        assertNull(event.getLatitude());
        assertNull(event.getLongitude());
    }

    @Test
    void sosWithLocationPutsAMapLinkInTheEmailAndStoresTheLocation() throws Exception {
        String email = uniqueEmail();
        addContact(tokenA, "Locator", email);

        sos(tokenA, "{\"latitude\":-23.9045,\"longitude\":29.4689}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationShared").value(true));

        verify(emailService).sendSosEmail(eq(email), eq("Locator"), eq(userA.getUsername()), any(), eq(null),
                eq("https://www.google.com/maps?q=-23.904500,29.468900"));

        SosEvent event = sosEventRepository.findByUserOrderByCreatedAtDesc(userA).get(0);
        assertEquals(-23.9045, event.getLatitude(), 0.0001);
        assertEquals(29.4689, event.getLongitude(), 0.0001);
    }

    @Test
    void sosWorksWithNoBodyAtAll() throws Exception {
        addContact(tokenA, "Anyone", uniqueEmail());
        send(post("/api/sos"), tokenA, null).andExpect(status().isOk());
    }

    @Test
    void sosOnlyEmailsTheSendersOwnContacts() throws Exception {
        String emailA = uniqueEmail();
        String emailB = uniqueEmail();
        addContact(tokenA, "A's contact", emailA);
        addContact(tokenB, "B's contact", emailB);

        sos(tokenA, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.emailed.length()").value(1));

        verify(emailService).sendSosEmail(eq(emailA), any(), any(), any(), any(), any());
        verify(emailService, never()).sendSosEmail(eq(emailB), any(), any(), any(), any(), any());
    }

    @Test
    void sosWithNoContactsIsRefusedAndNothingIsStored() throws Exception {
        sos(tokenA, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
        assertTrue(sosEventRepository.findByUserOrderByCreatedAtDesc(userA).isEmpty());
    }

    @Test
    void sosWithOnlyOneCoordinateIsRefused() throws Exception {
        addContact(tokenA, "Someone", uniqueEmail());
        sos(tokenA, "{\"latitude\":-23.9}").andExpect(status().isBadRequest());
        sos(tokenA, "{\"latitude\":123,\"longitude\":29}").andExpect(status().isBadRequest());   // out of range
    }

    @Test
    void sosTellsTheUserWhoCouldNotBeEmailed() throws Exception {
        String goodEmail = uniqueEmail();
        String badEmail = uniqueEmail();
        addContact(tokenA, "Reachable", goodEmail);
        addContact(tokenA, "Unreachable", badEmail);
        when(emailService.sendSosEmail(eq(badEmail), any(), any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(false));

        sos(tokenA, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailed[0]").value("Reachable"))
                .andExpect(jsonPath("$.failed[0]").value("Unreachable"));
        assertEquals(1, sosEventRepository.findByUserOrderByCreatedAtDesc(userA).get(0).getNumberSent());
    }

    @Test
    void sosShowsAClearErrorWhenNoEmailCouldBeSent() throws Exception {
        addContact(tokenA, "Nobody reachable", uniqueEmail());
        when(emailService.sendSosEmail(any(), any(), any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(false));

        sos(tokenA, "{}")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").exists());
        assertTrue(sosEventRepository.findByUserOrderByCreatedAtDesc(userA).isEmpty());
    }

    @Test
    void sosIsLimitedToThreePerHourPerUser() throws Exception {
        addContact(tokenA, "Limited", uniqueEmail());
        addContact(tokenB, "Not limited", uniqueEmail());

        for (int i = 0; i < 3; i++) {
            sos(tokenA, "{}").andExpect(status().isOk());
        }
        sos(tokenA, "{}")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error").exists());

        sos(tokenB, "{}").andExpect(status().isOk());   // the limit is per user
    }

    @Test
    void sosOlderThanAnHourDoNotCountTowardsTheLimit() throws Exception {
        addContact(tokenA, "Old events", uniqueEmail());
        for (int i = 0; i < 5; i++) {
            sosEventRepository.save(new SosEvent(userA, LocalDateTime.now().minusHours(2), 1, null, null));
        }
        sos(tokenA, "{}").andExpect(status().isOk());
    }

    // ---------- SOS history ----------

    @Test
    void historyIsPrivate_andDeletingItRemovesOldRecordsAndTheLocationOfRecentOnes() throws Exception {
        addContact(tokenA, "History", uniqueEmail());
        sosEventRepository.save(new SosEvent(userA, LocalDateTime.now().minusHours(3), 1, -23.9, 29.4));
        sos(tokenA, "{\"latitude\":-23.9,\"longitude\":29.4}").andExpect(status().isOk());

        send(get("/api/sos"), tokenA, null).andExpect(jsonPath("$.length()").value(2));
        send(get("/api/sos"), tokenB, null).andExpect(jsonPath("$.length()").value(0));   // B sees nothing of A's

        // B deleting "their" history changes nothing for A
        send(delete("/api/sos"), tokenB, null).andExpect(status().isOk());
        assertEquals(2, sosEventRepository.findByUserOrderByCreatedAtDesc(userA).size());

        send(delete("/api/sos"), tokenA, null).andExpect(status().isOk());
        var left = sosEventRepository.findByUserOrderByCreatedAtDesc(userA);
        assertEquals(1, left.size());              // the old one is gone; the last hour stays for the limit
        assertNull(left.get(0).getLatitude());     // ...but its location is gone
        assertNull(left.get(0).getLongitude());
    }

    @Test
    void deletingHistoryDoesNotResetTheHourlyLimit() throws Exception {
        addContact(tokenA, "Cannot dodge", uniqueEmail());
        for (int i = 0; i < 3; i++) {
            sos(tokenA, "{}").andExpect(status().isOk());
        }
        send(delete("/api/sos"), tokenA, null).andExpect(status().isOk());
        sos(tokenA, "{}").andExpect(status().isTooManyRequests());
    }

    // ---------- Share my location ----------

    @Test
    void shareLocationEmailsOnlyTheChosenContactsAndStoresNothing() throws Exception {
        String chosenEmail = uniqueEmail();
        String otherEmail = uniqueEmail();
        long chosen = addContact(tokenA, "Chosen", chosenEmail);
        addContact(tokenA, "Not chosen", otherEmail);

        send(post("/api/share-location"), tokenA,
                "{\"latitude\":-23.9,\"longitude\":29.4,\"contactIds\":[" + chosen + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailed[0]").value("Chosen"))
                .andExpect(jsonPath("$.emailed.length()").value(1));

        verify(emailService).sendLocationEmail(eq(chosenEmail), eq("Chosen"), eq(userA.getUsername()), any(),
                eq("https://www.google.com/maps?q=-23.900000,29.400000"));
        verify(emailService, never()).sendLocationEmail(eq(otherEmail), any(), any(), any(), any());
        assertTrue(sosEventRepository.findByUserOrderByCreatedAtDesc(userA).isEmpty());   // the location is not stored
    }

    @Test
    void shareLocationCannotUseAnotherUsersContact() throws Exception {
        String victimEmail = uniqueEmail();
        long victimContact = addContact(tokenA, "A's contact", victimEmail);

        send(post("/api/share-location"), tokenB,
                "{\"latitude\":-23.9,\"longitude\":29.4,\"contactIds\":[" + victimContact + "]}")
                .andExpect(status().isNotFound());

        verify(emailService, never()).sendLocationEmail(any(), any(), any(), any(), any());
    }

    @Test
    void shareLocationNeedsAtLeastOneContactAndACoordinate() throws Exception {
        send(post("/api/share-location"), tokenA, "{\"latitude\":-23.9,\"longitude\":29.4,\"contactIds\":[]}")
                .andExpect(status().isBadRequest());
        send(post("/api/share-location"), tokenA, "{\"contactIds\":[1]}")
                .andExpect(status().isBadRequest());
    }
}
