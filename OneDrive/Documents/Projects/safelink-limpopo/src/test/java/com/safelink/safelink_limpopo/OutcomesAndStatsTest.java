package com.safelink.safelink_limpopo;

import com.jayway.jsonpath.JsonPath;
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.CustomUserDetailsService;
import com.safelink.safelink_limpopo.security.JwtUtil;
import com.safelink.safelink_limpopo.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests outcomes (moderator changes and user requests), the timeline, "My reports" (/mine),
 * the fresh lists after a report and the public statistics.
 *
 * - @Transactional: every test is rolled back, so NO test data is left in the database.
 * - @MockitoBean EmailService: no real email can be sent (these flows send none, this is a safety net).
 * - Every user, name and place is unique, so other rows in the database do not matter.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OutcomesAndStatsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private MissingPersonCaseRepository caseRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CustomUserDetailsService userDetailsService;

    @MockitoBean private EmailService emailService;

    private User member;
    private User otherMember;
    private User moderator;
    private String memberToken;
    private String otherToken;
    private String moderatorToken;
    private String unique;

    @BeforeEach
    void setUp() {
        unique = UUID.randomUUID().toString().substring(0, 8);
        member = saveUser(Role.COMMUNITY_MEMBER);
        otherMember = saveUser(Role.COMMUNITY_MEMBER);
        moderator = saveUser(Role.MODERATOR);
        memberToken = tokenFor(member);
        otherToken = tokenFor(otherMember);
        moderatorToken = tokenFor(moderator);
    }

    // ---------- helpers ----------

    private User saveUser(Role role) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername("test_" + id);
        user.setEmail("test_" + id + "@example.test");
        user.setPassword(passwordEncoder.encode("Str0ng!Pass"));
        user.setEmailVerified(true);
        user.setRole(role);
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        return jwtUtil.generateToken(userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private ResultActions call(MockHttpServletRequestBuilder request, String token, String json) throws Exception {
        if (json != null) request.contentType(MediaType.APPLICATION_JSON).content(json);
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mockMvc.perform(request);
    }

    private static String outcomeJson(String status, String note) {
        return "{\"status\":\"" + status + "\"" + (note == null ? "" : ",\"note\":\"" + note + "\"") + "}";
    }

    /** Reports a missing person case through the API (the way a browser does) and returns its id. */
    private long reportCase(String token, String name) throws Exception {
        String body = call(post("/api/missing-persons"), token,
                "{\"fullName\":\"" + name + "\",\"lastSeenPlace\":\"Place " + name + "\",\"lastSeenDateTime\":\"2026-09-01T10:00\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** Reports an incident through the API and returns its id. */
    private long reportIncident(String token, String place) throws Exception {
        String body = call(post("/api/incidents"), token,
                "{\"incidentType\":\"CRIME\",\"description\":\"Something happened here\",\"locationText\":\"" + place + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    // ---------- outcomes: who may change them ----------

    @Test
    void communityMemberGets403OnOutcomeChanges() throws Exception {
        long caseId = reportCase(memberToken, "Person " + unique);
        long incidentId = reportIncident(memberToken, "Place " + unique);

        call(post("/api/missing-persons/" + caseId + "/outcome"), memberToken, outcomeJson("FOUND_SAFE", null))
                .andExpect(status().isForbidden());
        call(post("/api/incidents/" + incidentId + "/outcome"), memberToken, outcomeJson("RESOLVED", "Help received"))
                .andExpect(status().isForbidden());
        // Not logged in at all: also refused
        call(post("/api/incidents/" + incidentId + "/outcome"), null, outcomeJson("RESOLVED", "Help received"))
                .andExpect(status().isForbidden());
        // The older status endpoint is still moderator-only
        call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .patch("/api/missing-persons/" + caseId + "/status?status=FOUND_SAFE"), memberToken, null)
                .andExpect(status().isForbidden());

        // Nothing changed
        call(get("/api/missing-persons/" + caseId), null, null).andExpect(jsonPath("$.status").value("MISSING"));
        call(get("/api/incidents/" + incidentId), null, null).andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void moderatorMarksAPersonFoundSafeAndTheTimelineShowsIt() throws Exception {
        long caseId = reportCase(memberToken, "Person " + unique);

        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("FOUND_SAFE", "Home with family"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FOUND_SAFE"));

        call(get("/api/missing-persons/" + caseId), null, null).andExpect(jsonPath("$.status").value("FOUND_SAFE"));
        // The timeline is public; it has the status, the note and the time, but not who
        call(get("/api/missing-persons/" + caseId + "/updates"), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("FOUND_SAFE"))
                .andExpect(jsonPath("$[0].note").value("Home with family"))
                .andExpect(jsonPath("$[0].changedAt").isString())
                .andExpect(jsonPath("$[0].changedBy").doesNotExist());
    }

    @Test
    void closingACaseNeedsAReasonAndOnlyTheAllowedStatusesWork() throws Exception {
        long caseId = reportCase(memberToken, "Person " + unique);
        long incidentId = reportIncident(memberToken, "Place " + unique);

        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("CLOSED", null))
                .andExpect(status().isBadRequest());
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("CLOSED", "  "))
                .andExpect(status().isBadRequest());
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("FOUND_DECEASED", "x"))
                .andExpect(status().isBadRequest());
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("NOT_A_STATUS", "x"))
                .andExpect(status().isBadRequest());
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("CLOSED", "Reported by mistake"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));

        // Incidents: only IN_PROGRESS or RESOLVED, and a note is needed
        call(post("/api/incidents/" + incidentId + "/outcome"), moderatorToken, outcomeJson("RESOLVED", null))
                .andExpect(status().isBadRequest());
        call(post("/api/incidents/" + incidentId + "/outcome"), moderatorToken, outcomeJson("VERIFIED", "x"))
                .andExpect(status().isBadRequest());
        call(post("/api/incidents/" + incidentId + "/outcome"), moderatorToken, outcomeJson("IN_PROGRESS", "Police responded"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        call(post("/api/incidents/" + incidentId + "/outcome"), moderatorToken, outcomeJson("RESOLVED", "Help received"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RESOLVED"));

        // Both changes are on the timeline, oldest first
        call(get("/api/incidents/" + incidentId + "/updates"), null, null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[1].status").value("RESOLVED"));
    }

    // ---------- outcomes: the "please confirm" request ----------

    @Test
    void aRequestChangesNothingUntilAModeratorConfirms() throws Exception {
        long caseId = reportCase(memberToken, "Person " + unique);
        long incidentId = reportIncident(memberToken, "Place " + unique);

        // Another ordinary user sends the requests
        call(post("/api/missing-persons/" + caseId + "/found-request"), otherToken, null).andExpect(status().isOk());
        call(post("/api/missing-persons/" + caseId + "/found-request"), otherToken, null).andExpect(status().isOk()); // double click
        call(post("/api/incidents/" + incidentId + "/help-request"), otherToken, null).andExpect(status().isOk());

        // Nothing changed publicly, and there is no timeline line
        call(get("/api/missing-persons/" + caseId), null, null).andExpect(jsonPath("$.status").value("MISSING"));
        call(get("/api/incidents/" + incidentId), null, null).andExpect(jsonPath("$.status").value("PENDING"));
        call(get("/api/missing-persons/" + caseId + "/updates"), null, null).andExpect(jsonPath("$.length()").value(0));

        // An ordinary user cannot see the request list; a moderator can (one request per case, no names)
        call(get("/api/requests"), otherToken, null).andExpect(status().isForbidden());
        String list = call(get("/api/requests"), moderatorToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.caseType == 'MISSING_PERSON' && @.caseId == " + caseId + ")]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.caseType == 'INCIDENT' && @.caseId == " + incidentId + ")]", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        assertFalse(list.contains(otherMember.getUsername()), "the request list must not show who asked");

        // The moderator confirms the person was found: the status changes and the request is closed
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("FOUND_SAFE", "Confirmed by family"))
                .andExpect(status().isOk());
        call(get("/api/missing-persons/" + caseId), null, null).andExpect(jsonPath("$.status").value("FOUND_SAFE"));
        call(get("/api/requests"), moderatorToken, null)
                .andExpect(jsonPath("$[?(@.caseType == 'MISSING_PERSON' && @.caseId == " + caseId + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.caseType == 'INCIDENT' && @.caseId == " + incidentId + ")]", hasSize(1)));

        // The moderator does not confirm the incident: the requests close, the incident stays as it was
        call(post("/api/incidents/" + incidentId + "/requests/dismiss"), otherToken, null).andExpect(status().isForbidden());
        call(post("/api/incidents/" + incidentId + "/requests/dismiss"), moderatorToken, null).andExpect(status().isOk());
        call(get("/api/requests"), moderatorToken, null)
                .andExpect(jsonPath("$[?(@.caseType == 'INCIDENT' && @.caseId == " + incidentId + ")]").isEmpty());
        call(get("/api/incidents/" + incidentId), null, null).andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void requestsAreRefusedForClosedCasesAndUnknownCases() throws Exception {
        long caseId = reportCase(memberToken, "Person " + unique);
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken, outcomeJson("FOUND_SAFE", null)).andExpect(status().isOk());

        call(post("/api/missing-persons/" + caseId + "/found-request"), otherToken, null).andExpect(status().isBadRequest());
        call(post("/api/missing-persons/999999999/found-request"), otherToken, null).andExpect(status().isNotFound());
        call(post("/api/incidents/999999999/help-request"), otherToken, null).andExpect(status().isNotFound());
        call(post("/api/missing-persons/" + caseId + "/found-request"), null, null).andExpect(status().isForbidden());
    }

    // ---------- public display rules ----------

    @Test
    void foundDeceasedIsShownPubliclyAsCaseClosed() throws Exception {
        MissingPersonCase c = new MissingPersonCase();
        c.setFullName("Person " + unique);
        c.setLastSeenDateTime(LocalDateTime.now().minusDays(3));
        c.setStatus(MissingPersonStatus.FOUND_DECEASED);
        caseRepository.save(c);

        String all = call(get("/api/missing-persons"), null, null).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.fullName == 'Person " + unique + "')].status").value("CLOSED"))
                .andReturn().getResponse().getContentAsString();
        assertFalse(all.contains("FOUND_DECEASED"), "the list must never say FOUND_DECEASED");
        call(get("/api/missing-persons/" + c.getId()), null, null).andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void oldRowsWithoutAReporterStillWork() throws Exception {
        Incident old = new Incident();
        old.setIncidentType(IncidentType.OTHER);
        old.setDescription("Old incident " + unique);
        incidentRepository.save(old);   // no place text, no reporter, like a row from before these columns existed

        call(get("/api/incidents/" + old.getId()), null, null).andExpect(status().isOk());
        call(get("/api/incidents/" + old.getId() + "/updates"), null, null)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        call(get("/api/incidents"), null, null)
                .andExpect(jsonPath("$[?(@.id == " + old.getId() + ")]").exists());
        // ...and it is nobody's "My report"
        call(get("/api/incidents/mine"), memberToken, null)
                .andExpect(jsonPath("$[?(@.id == " + old.getId() + ")]").isEmpty());
    }

    // ---------- fresh lists after a report ----------

    @Test
    void aReportedIncidentAndCaseAreInThePublicListsAtOnceWithoutTheReportersName() throws Exception {
        long incidentId = reportIncident(memberToken, "Place " + unique);
        long caseId = reportCase(memberToken, "Person " + unique);

        String incidents = call(get("/api/incidents"), null, null)
                .andExpect(jsonPath("$[?(@.id == " + incidentId + ")].locationText").value("Place " + unique))
                .andReturn().getResponse().getContentAsString();
        String cases = call(get("/api/missing-persons"), null, null)
                .andExpect(jsonPath("$[?(@.id == " + caseId + ")].fullName").value("Person " + unique))
                .andReturn().getResponse().getContentAsString();

        // Nothing about the reporter is in the public answers
        assertFalse(incidents.contains(member.getUsername()) || incidents.contains(member.getEmail()));
        assertFalse(cases.contains(member.getUsername()) || cases.contains(member.getEmail()));
        assertFalse(incidents.contains("reportedBy"));
        assertFalse(cases.contains("reportedBy"));
    }

    // ---------- My reports ----------

    @Test
    void mineReturnsOnlyTheCallersOwnReports() throws Exception {
        long myIncident = reportIncident(memberToken, "Mine " + unique);
        long myCase = reportCase(memberToken, "Mine " + unique);
        long theirIncident = reportIncident(otherToken, "Theirs " + unique);
        long theirCase = reportCase(otherToken, "Theirs " + unique);

        call(get("/api/incidents/mine"), memberToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(myIncident))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        call(get("/api/missing-persons/mine"), memberToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(myCase));

        call(get("/api/incidents/mine"), otherToken, null).andExpect(jsonPath("$[0].id").value(theirIncident));
        call(get("/api/missing-persons/mine"), otherToken, null).andExpect(jsonPath("$[0].id").value(theirCase));

        // A user who reported nothing gets an empty list
        call(get("/api/incidents/mine"), moderatorToken, null).andExpect(jsonPath("$.length()").value(0));

        // "My reports" is not public
        call(get("/api/incidents/mine"), null, null).andExpect(status().isForbidden());
        call(get("/api/missing-persons/mine"), null, null).andExpect(status().isForbidden());
    }

    // ---------- statistics ----------

    @Test
    void statisticsAreNumbersOnlyWithNoNamesPlacesOrDeaths() throws Exception {
        // A case that died and one that is safe, with a recognisable name and place
        MissingPersonCase deceased = new MissingPersonCase();
        deceased.setFullName("Secret Name " + unique);
        deceased.setLastSeenPlace("Secret Place " + unique);
        deceased.setLastSeenDateTime(LocalDateTime.now().minusDays(2));
        deceased.setStatus(MissingPersonStatus.FOUND_DECEASED);
        caseRepository.save(deceased);
        reportIncident(memberToken, "Secret Village " + unique);

        String body = call(get("/api/stats"), null, null)   // public: no token
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.note").value("Community-submitted reports, not official crime statistics. Some are unverified."))
                .andExpect(jsonPath("$.byType").isArray())
                .andExpect(jsonPath("$.byStatus").isArray())
                .andExpect(jsonPath("$.perMonth.length()").value(6))
                .andExpect(jsonPath("$.missingPersons.length()").value(2))
                .andReturn().getResponse().getContentAsString();

        // No names, places or user details, and nothing about deaths
        assertFalse(body.contains(unique), "statistics must not contain any name or place");
        assertFalse(body.toLowerCase().contains("deceased"), "statistics must not mention deaths");
        assertFalse(body.contains(member.getUsername()));
        for (String forbidden : List.of("fullName", "locationText", "lastSeenPlace", "latitude", "longitude", "description")) {
            assertFalse(body.contains(forbidden), "statistics must not contain " + forbidden);
        }

        // Every count is either 5 or more, or hidden as "fewer than 5"
        List<Object> counts = JsonPath.read(body, "$..[?(@.key)]");
        assertFalse(counts.isEmpty());
        for (Object row : counts) {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> r = (java.util.Map<String, Object>) row;
            Object value = r.get("value");
            if (value == null) {
                assertEquals("fewer than 5", r.get("text"));
            } else {
                assertTrue(((Number) value).intValue() >= 5, "counts below 5 must be hidden: " + r);
                assertEquals(String.valueOf(value), r.get("text"));
            }
        }
    }
}
