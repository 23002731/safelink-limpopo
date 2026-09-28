package com.safelink.safelink_limpopo;

import com.jayway.jsonpath.JsonPath;
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.Sighting;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import com.safelink.safelink_limpopo.repository.SightingRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.CustomUserDetailsService;
import com.safelink.safelink_limpopo.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the "Village, area or landmark" text on incidents, missing persons (last seen place) and
 * sightings, and the check that a map pin is inside Limpopo.
 *
 * - @Transactional: every test is rolled back, so NO test data is left in the database.
 * - No emails are involved.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LocationTextTest {

    // A place in Limpopo (near Polokwane) and one outside it (Cape Town)
    private static final String PIN_IN_LIMPOPO = "\"latitude\":-23.9045,\"longitude\":29.4689";
    private static final String PIN_OUTSIDE = "\"latitude\":-33.9249,\"longitude\":18.4241";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private MissingPersonCaseRepository caseRepository;
    @Autowired private SightingRepository sightingRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CustomUserDetailsService userDetailsService;

    private String token;

    @BeforeEach
    void logIn() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername("test_" + unique);
        user.setEmail("test_" + unique + "@example.test");
        user.setPassword(passwordEncoder.encode("Str0ng!Pass"));
        user.setEmailVerified(true);
        userRepository.save(user);
        token = jwtUtil.generateToken(userDetailsService.loadUserByUsername(user.getUsername()));
    }

    // ---------- helpers ----------

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(request);
    }

    private static String incidentJson(String locationText, String pin) {
        return "{\"incidentType\":\"CRIME\",\"description\":\"Something happened here today\""
                + (locationText == null ? "" : ",\"locationText\":\"" + locationText + "\"")
                + (pin == null ? "" : "," + pin) + "}";
    }

    private static String missingJson(String place, String pin) {
        return "{\"fullName\":\"Test Person\",\"lastSeenDateTime\":\"2026-09-01T10:00\""
                + (place == null ? "" : ",\"lastSeenPlace\":\"" + place + "\"")
                + (pin == null ? "" : "," + pin.replace("latitude", "lastSeenLatitude").replace("longitude", "lastSeenLongitude"))
                + "}";
    }

    private static String sightingJson(String place, String pin) {
        return "{\"description\":\"Seen walking along the road\",\"sightingDateTime\":\"2026-09-02T08:30\""
                + (place == null ? "" : ",\"locationText\":\"" + place + "\"")
                + (pin == null ? "" : "," + pin) + "}";
    }

    private long createCase() throws Exception {
        String body = send(post("/api/missing-persons"), missingJson("Mokopane", null))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // ---------- incidents ----------

    @Test
    void incidentIsSavedAndReturnedWithItsPlaceTextAndPin() throws Exception {
        send(post("/api/incidents"), incidentJson("  Near the taxi rank, Seshego  ", PIN_IN_LIMPOPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationText").value("Near the taxi rank, Seshego"))   // spaces trimmed
                .andExpect(jsonPath("$.latitude").value(-23.9045))
                .andExpect(jsonPath("$.longitude").value(29.4689));

        // The public list (used by the map popups) contains the text too
        mockMvc.perform(get("/api/incidents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.locationText == 'Near the taxi rank, Seshego')]").exists());
    }

    @Test
    void incidentWithPlaceTextButNoPinIsStillSaved() throws Exception {
        send(post("/api/incidents"), incidentJson("Ga-Mamabolo village", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationText").value("Ga-Mamabolo village"))
                .andExpect(jsonPath("$.latitude").doesNotExist())
                .andExpect(jsonPath("$.longitude").doesNotExist());
    }

    @Test
    void incidentNeedsAPlaceText() throws Exception {
        send(post("/api/incidents"), incidentJson(null, PIN_IN_LIMPOPO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.locationText").value("Village, area or landmark is required"));
        send(post("/api/incidents"), incidentJson("   ", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.locationText").exists());
    }

    @Test
    void placeTextCanBeAtMost200Characters() throws Exception {
        send(post("/api/incidents"), incidentJson("x".repeat(200), null)).andExpect(status().isOk());
        send(post("/api/incidents"), incidentJson("x".repeat(201), null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.locationText").exists());
    }

    @Test
    void incidentPinOutsideLimpopoIsRefused() throws Exception {
        send(post("/api/incidents"), incidentJson("Cape Town", PIN_OUTSIDE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.latitude").value("The map pin must be inside Limpopo"))
                .andExpect(jsonPath("$.longitude").value("The map pin must be inside Limpopo"));
    }

    @Test
    void incidentsSavedBeforeTheColumnExistedStillWork() throws Exception {
        // An "old" row: no place text (the column is nullable)
        Incident old = new Incident();
        old.setIncidentType(IncidentType.CRIME);
        old.setDescription("An old report without a place text");
        Incident saved = incidentRepository.save(old);

        mockMvc.perform(get("/api/incidents/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationText").doesNotExist());
    }

    @Test
    void reportingAnIncidentStillNeedsALogin() throws Exception {
        mockMvc.perform(post("/api/incidents").contentType(MediaType.APPLICATION_JSON)
                        .content(incidentJson("Somewhere", null)))
                .andExpect(status().is4xxClientError());
    }

    // ---------- missing persons ----------

    @Test
    void missingPersonIsSavedAndReturnedWithTheLastSeenPlace() throws Exception {
        send(post("/api/missing-persons"), missingJson("Marble Hall, near the school", PIN_IN_LIMPOPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeenPlace").value("Marble Hall, near the school"))
                .andExpect(jsonPath("$.lastSeenLatitude").value(-23.9045))
                .andExpect(jsonPath("$.lastSeenLongitude").value(29.4689));
    }

    @Test
    void missingPersonWithPlaceButNoPinIsStillSaved() throws Exception {
        send(post("/api/missing-persons"), missingJson("Thohoyandou market", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastSeenPlace").value("Thohoyandou market"))
                .andExpect(jsonPath("$.lastSeenLatitude").doesNotExist());
    }

    @Test
    void missingPersonNeedsALastSeenPlace_andAPinInsideLimpopo() throws Exception {
        send(post("/api/missing-persons"), missingJson(null, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.lastSeenPlace").exists());
        send(post("/api/missing-persons"), missingJson("x".repeat(201), null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.lastSeenPlace").exists());
        send(post("/api/missing-persons"), missingJson("Cape Town", PIN_OUTSIDE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.lastSeenLatitude").exists());
    }

    @Test
    void missingPersonsSavedBeforeTheColumnExistedStillWork() throws Exception {
        MissingPersonCase old = new MissingPersonCase();
        old.setFullName("Old Case");
        old.setLastSeenDateTime(LocalDateTime.now().minusDays(3));
        MissingPersonCase saved = caseRepository.save(old);

        mockMvc.perform(get("/api/missing-persons/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Old Case"))
                .andExpect(jsonPath("$.lastSeenPlace").doesNotExist());
    }

    // ---------- sightings ----------

    @Test
    void sightingIsSavedAndReturnedWithItsPlaceText() throws Exception {
        long caseId = createCase();

        send(post("/api/missing-persons/" + caseId + "/sightings"), sightingJson("Bus stop in Lebowakgomo", PIN_IN_LIMPOPO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationText").value("Bus stop in Lebowakgomo"))
                .andExpect(jsonPath("$.latitude").value(-23.9045));

        mockMvc.perform(get("/api/missing-persons/" + caseId + "/sightings"))
                .andExpect(jsonPath("$[0].locationText").value("Bus stop in Lebowakgomo"));
    }

    @Test
    void sightingNeedsAPlaceText_andAPinInsideLimpopo() throws Exception {
        long caseId = createCase();

        send(post("/api/missing-persons/" + caseId + "/sightings"), sightingJson(null, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.locationText").exists());
        send(post("/api/missing-persons/" + caseId + "/sightings"), sightingJson("Cape Town", PIN_OUTSIDE))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.latitude").exists());
        assertEquals(0, sightingRepository.findByMissingPersonCaseId(caseId).size());
    }

    @Test
    void sightingsSavedBeforeTheColumnExistedStillWork() throws Exception {
        long caseId = createCase();
        Sighting old = new Sighting();
        old.setMissingPersonCase(caseRepository.findById(caseId).orElseThrow());
        old.setDescription("An old sighting without a place text");
        old.setSightingDateTime(LocalDateTime.now().minusDays(1));
        sightingRepository.save(old);

        mockMvc.perform(get("/api/missing-persons/" + caseId + "/sightings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].locationText").doesNotExist());
    }
}
