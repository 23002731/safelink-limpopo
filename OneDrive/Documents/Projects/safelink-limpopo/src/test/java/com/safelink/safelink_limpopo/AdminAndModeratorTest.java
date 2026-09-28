package com.safelink.safelink_limpopo;

import com.jayway.jsonpath.JsonPath;
import com.safelink.safelink_limpopo.entity.AuditAction;
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.CustomUserDetailsService;
import com.safelink.safelink_limpopo.security.JwtUtil;
import com.safelink.safelink_limpopo.service.AuditService;
import com.safelink.safelink_limpopo.service.EmailService;
import com.safelink.safelink_limpopo.service.UserAdminService;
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
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the administrator pages (users and roles, audit log) and the moderator dashboard.
 *
 * - @Transactional: every test is rolled back, so NO test data is left in the database.
 * - @MockitoBean EmailService: no real email can be sent (the SOS test uses the mock).
 * - Every user and place is unique, so other rows in the database do not matter.
 *   (One test switches the other administrators off INSIDE its transaction, to test "the last admin".
 *   The rollback puts them back.)
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminAndModeratorTest {

    private static final String PASSWORD = "Str0ng!Pass";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private UserAdminService userAdminService;
    @Autowired private AuditService auditService;

    @MockitoBean private EmailService emailService;

    private User admin;
    private User admin2;
    private User moderator;
    private User moderator2;
    private User member;
    private String adminToken;
    private String moderatorToken;
    private String moderator2Token;
    private String memberToken;
    private String unique;

    @BeforeEach
    void setUp() {
        unique = UUID.randomUUID().toString().substring(0, 8);
        admin = saveUser(Role.ADMIN);
        admin2 = saveUser(Role.ADMIN);
        moderator = saveUser(Role.MODERATOR);
        moderator2 = saveUser(Role.MODERATOR);
        member = saveUser(Role.COMMUNITY_MEMBER);
        adminToken = tokenFor(admin);
        moderatorToken = tokenFor(moderator);
        moderator2Token = tokenFor(moderator2);
        memberToken = tokenFor(member);
    }

    // ---------- helpers ----------

    private User saveUser(Role role) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        User user = new User();
        user.setUsername("test_" + id);
        user.setEmail("test_" + id + "@example.test");
        user.setPassword(passwordEncoder.encode(PASSWORD));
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

    private ResultActions login(User user, String password) throws Exception {
        return call(post("/api/auth/login"), null,
                "{\"username\":\"" + user.getUsername() + "\",\"password\":\"" + password + "\"}");
    }

    /** Reports an incident through the API as the owner of `token`, and returns its id. */
    private long reportIncident(String token, String type, String place) throws Exception {
        String body = call(post("/api/incidents"), token,
                "{\"incidentType\":\"" + type + "\",\"description\":\"Something happened here\",\"locationText\":\"" + place + "\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** The audit entries (as the administrator sees them) for one action. */
    private String auditFor(String action) throws Exception {
        return call(get("/api/admin/audit?action=" + action), adminToken, null)
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** Makes `keep` the only active administrator, by switching the others off (rolled back after the test). */
    private void makeOnlyAdmin(User keep) {
        for (User other : userRepository.findAll()) {
            if (other.getRole() == Role.ADMIN && !other.getId().equals(keep.getId())) {
                other.setActive(false);
                userRepository.save(other);
            }
        }
    }

    // ---------- who may call what ----------

    @Test
    void communityMemberGets403OnEveryAdminAndModeratorEndpoint() throws Exception {
        long incidentId = reportIncident(memberToken, "CRIME", "Place " + unique);

        // Every admin endpoint
        String[][] adminCalls = {
                {"GET", "/api/admin/users", null},
                {"PATCH", "/api/admin/users/" + moderator.getId() + "/role", "{\"role\":\"ADMIN\"}"},
                {"PATCH", "/api/admin/users/" + moderator.getId() + "/active", "{\"active\":false}"},
                {"GET", "/api/admin/audit", null},
                {"GET", "/api/admin/audit/actions", null},
        };
        // Every moderator endpoint
        String[][] moderatorCalls = {
                {"GET", "/api/moderator/queue", null},
                {"GET", "/api/moderator/stats", null},
                {"GET", "/api/moderator/moderators", null},
                {"POST", "/api/moderator/incidents/" + incidentId + "/verify", null},
                {"POST", "/api/moderator/incidents/" + incidentId + "/reject", "{\"reason\":\"No\"}"},
                {"POST", "/api/moderator/incidents/" + incidentId + "/assign", "{\"moderatorId\":" + moderator.getId() + "}"},
        };

        for (String[] c : adminCalls) {
            call(request(c), memberToken, c[2]).andExpect(status().isForbidden());
            call(request(c), moderatorToken, c[2]).andExpect(status().isForbidden());   // a moderator is not an admin
            call(request(c), null, c[2]).andExpect(status().isForbidden());             // not logged in
        }
        for (String[] c : moderatorCalls) {
            call(request(c), memberToken, c[2]).andExpect(status().isForbidden());
            call(request(c), null, c[2]).andExpect(status().isForbidden());
        }

        // Nothing was changed by the refused calls
        call(get("/api/incidents/" + incidentId), null, null).andExpect(jsonPath("$.status").value("PENDING"));
        assertEquals(Role.MODERATOR, userRepository.findById(moderator.getId()).orElseThrow().getRole());
        assertTrue(userRepository.findById(moderator.getId()).orElseThrow().isActive());

        // The right roles get through
        call(get("/api/admin/users"), adminToken, null).andExpect(status().isOk());
        call(get("/api/moderator/queue"), moderatorToken, null).andExpect(status().isOk());
        call(get("/api/moderator/queue"), adminToken, null).andExpect(status().isOk());   // an admin can moderate too
    }

    // {method, path, body} -> the request builder
    private MockHttpServletRequestBuilder request(String[] call) {
        return switch (call[0]) {
            case "GET" -> get(call[1]);
            case "PATCH" -> patch(call[1]);
            default -> post(call[1]);
        };
    }

    // ---------- users and roles ----------

    @Test
    void adminListsUsersAndChangesARoleAndItIsAudited() throws Exception {
        call(get("/api/admin/users"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username == '" + member.getUsername() + "')].role").value("COMMUNITY_MEMBER"))
                .andExpect(jsonPath("$[?(@.username == '" + member.getUsername() + "')].active").value(true));
        // The list never contains passwords or email addresses
        String list = call(get("/api/admin/users"), adminToken, null).andReturn().getResponse().getContentAsString();
        assertFalse(list.contains("password") || list.contains(member.getEmail()));

        call(patch("/api/admin/users/" + member.getId() + "/role"), adminToken, "{\"role\":\"MODERATOR\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("MODERATOR"));
        assertEquals(Role.MODERATOR, userRepository.findById(member.getId()).orElseThrow().getRole());

        // The audit trail says who changed whom
        call(get("/api/admin/audit?action=ROLE_CHANGED"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + member.getId() + ")]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.entityId == " + member.getId() + ")].username").value(admin.getUsername()))
                .andExpect(jsonPath("$[?(@.entityId == " + member.getId() + ")].details")
                        .value(member.getUsername() + ": COMMUNITY_MEMBER -> MODERATOR"));

        // A bad role name is refused
        call(patch("/api/admin/users/" + member.getId() + "/role"), adminToken, "{\"role\":\"KING\"}")
                .andExpect(status().isBadRequest());
        call(patch("/api/admin/users/999999999/role"), adminToken, "{\"role\":\"ADMIN\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void anAdminCannotChangeTheirOwnRoleOrDeactivateThemselves() throws Exception {
        // admin and admin2 are both active administrators, so this is not the "last admin" rule
        call(patch("/api/admin/users/" + admin.getId() + "/role"), adminToken, "{\"role\":\"MODERATOR\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("You cannot change your own role. Ask another administrator."));
        call(patch("/api/admin/users/" + admin.getId() + "/active"), adminToken, "{\"active\":false}")
                .andExpect(status().isBadRequest());

        User again = userRepository.findById(admin.getId()).orElseThrow();
        assertEquals(Role.ADMIN, again.getRole());
        assertTrue(again.isActive());

        // But an admin CAN change another admin (there is still one left)
        call(patch("/api/admin/users/" + admin2.getId() + "/role"), adminToken, "{\"role\":\"MODERATOR\"}")
                .andExpect(status().isOk());
    }

    @Test
    void theLastAdminCannotBeDemotedOrDeactivated() throws Exception {
        makeOnlyAdmin(admin);

        // Through the API (the admin acting on themselves)
        call(patch("/api/admin/users/" + admin.getId() + "/role"), adminToken, "{\"role\":\"COMMUNITY_MEMBER\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("There must always be at least one active administrator."));
        call(patch("/api/admin/users/" + admin.getId() + "/active"), adminToken, "{\"active\":false}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("There must always be at least one active administrator."));

        // Through the service, with somebody else as the actor: the rule protects the last admin no matter who asks
        ResponseStatusException demote = assertThrows(ResponseStatusException.class,
                () -> userAdminService.changeRole(admin.getId(), Role.COMMUNITY_MEMBER, moderator));
        assertEquals(400, demote.getStatusCode().value());
        ResponseStatusException deactivate = assertThrows(ResponseStatusException.class,
                () -> userAdminService.setActive(admin.getId(), false, moderator));
        assertEquals(400, deactivate.getStatusCode().value());

        User again = userRepository.findById(admin.getId()).orElseThrow();
        assertEquals(Role.ADMIN, again.getRole());
        assertTrue(again.isActive());

        // With a second active admin the first can be demoted: the rule counts ACTIVE administrators
        admin2.setActive(true);
        userRepository.save(admin2);
        userAdminService.changeRole(admin.getId(), Role.COMMUNITY_MEMBER, admin2);
        assertEquals(Role.COMMUNITY_MEMBER, userRepository.findById(admin.getId()).orElseThrow().getRole());
    }

    // ---------- deactivated accounts ----------

    @Test
    void aDeactivatedUserCannotLogInOrUseAnOldToken() throws Exception {
        // Before: login works and the token works
        login(member, PASSWORD).andExpect(status().isOk());
        call(get("/api/incidents/mine"), memberToken, null).andExpect(status().isOk());

        call(patch("/api/admin/users/" + member.getId() + "/active"), adminToken, "{\"active\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        // Right password: told the account is deactivated. Wrong password: the same answer as any wrong login.
        login(member, PASSWORD).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_DEACTIVATED"));
        login(member, "Wr0ng!Password").andExpect(status().isUnauthorized());
        // The token from before the deactivation stops working at once
        call(get("/api/incidents/mine"), memberToken, null).andExpect(status().isForbidden());

        // Reactivated: everything works again
        call(patch("/api/admin/users/" + member.getId() + "/active"), adminToken, "{\"active\":true}")
                .andExpect(status().isOk());
        login(member, PASSWORD).andExpect(status().isOk());
        call(get("/api/incidents/mine"), memberToken, null).andExpect(status().isOk());

        // Both changes are in the audit trail
        call(get("/api/admin/audit?action=USER_DEACTIVATED"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + member.getId() + ")]", hasSize(1)));
        call(get("/api/admin/audit?action=USER_REACTIVATED"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + member.getId() + ")]", hasSize(1)));
    }

    // ---------- audit trail ----------

    @Test
    void auditRowsAreWrittenForStatusOutcomeAssignmentAndSos() throws Exception {
        long incidentId = reportIncident(memberToken, "CRIME", "Place " + unique);

        // Verify (a status change), assign, then an outcome
        call(post("/api/moderator/incidents/" + incidentId + "/verify"), moderatorToken, null).andExpect(status().isOk());
        call(post("/api/moderator/incidents/" + incidentId + "/assign"), moderatorToken,
                "{\"moderatorId\":" + moderator2.getId() + "}").andExpect(status().isOk());
        call(post("/api/incidents/" + incidentId + "/outcome"), moderator2Token,
                "{\"status\":\"IN_PROGRESS\",\"note\":\"Police responded\"}").andExpect(status().isOk());

        call(get("/api/admin/audit?action=STATUS_CHANGED"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + incidentId + " && @.entityType == 'INCIDENT')].details")
                        .value("PENDING -> VERIFIED"))
                .andExpect(jsonPath("$[?(@.entityId == " + incidentId + ")].username").value(moderator.getUsername()));
        call(get("/api/admin/audit?action=ASSIGNED"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + incidentId + ")].details")
                        .value("Assigned to " + moderator2.getUsername()));
        call(get("/api/admin/audit?action=OUTCOME_SET"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + incidentId + ")].details")
                        .value("VERIFIED -> IN_PROGRESS: Police responded"))
                .andExpect(jsonPath("$[?(@.entityId == " + incidentId + ")].username").value(moderator2.getUsername()));

        // A missing person outcome is audited too
        String caseBody = call(post("/api/missing-persons"), memberToken,
                "{\"fullName\":\"Person " + unique + "\",\"lastSeenPlace\":\"Place\",\"lastSeenDateTime\":\"2026-09-01T10:00\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long caseId = ((Number) JsonPath.read(caseBody, "$.id")).longValue();
        call(post("/api/missing-persons/" + caseId + "/outcome"), moderatorToken,
                "{\"status\":\"FOUND_SAFE\",\"note\":\"Home\"}").andExpect(status().isOk());
        call(get("/api/admin/audit?action=OUTCOME_SET"), adminToken, null)
                .andExpect(jsonPath("$[?(@.entityId == " + caseId + " && @.entityType == 'MISSING_PERSON')]", hasSize(1)));

        // SOS: a contact, then an SOS with a location. The email service is a mock: nothing is sent.
        when(emailService.sendSosEmail(any(), any(), any(), any(), any(), any()))
                .thenReturn(CompletableFuture.completedFuture(true));
        String contactEmail = "contact_" + unique + "@example.test";
        call(post("/api/contacts"), memberToken,
                "{\"name\":\"Friend " + unique + "\",\"relationship\":\"FRIEND\",\"phone\":\"082 123 4567\",\"email\":\"" + contactEmail + "\"}")
                .andExpect(status().isCreated());
        call(post("/api/sos"), memberToken, "{\"latitude\":-23.912345,\"longitude\":29.412345}").andExpect(status().isOk());

        String sosAudit = auditFor("SOS_SENT");
        List<String> sosDetails = JsonPath.read(sosAudit, "$[?(@.username == '" + member.getUsername() + "')].details");
        assertEquals(List.of("Emailed 1 contact(s); location shared"), sosDetails);
        // No contact details and no coordinates in the log
        assertFalse(sosAudit.contains(contactEmail) || sosAudit.contains("082 123") || sosAudit.contains("23.9123"));
    }

    @Test
    void auditListIsTheLatest100NewestFirstAndCanBeFilteredByAction() throws Exception {
        for (int i = 0; i < 105; i++) {
            auditService.log(admin, AuditAction.ASSIGNED, "INCIDENT", 1L, "Row " + i);
        }
        auditService.log(admin, AuditAction.USER_DEACTIVATED, "USER", member.getId(), "one deactivation");

        String all = call(get("/api/admin/audit"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(100)))
                .andReturn().getResponse().getContentAsString();
        // Newest first: the ids go down
        List<Integer> ids = JsonPath.read(all, "$[*].id");
        for (int i = 1; i < ids.size(); i++) {
            assertTrue(ids.get(i - 1) > ids.get(i), "the list must be newest first");
        }
        // The newest row is the deactivation we wrote last
        assertEquals("USER_DEACTIVATED", JsonPath.read(all, "$[0].action"));

        // The filter
        String filtered = auditFor("USER_DEACTIVATED");
        List<String> actions = JsonPath.read(filtered, "$[*].action");
        assertFalse(actions.isEmpty());
        assertTrue(actions.stream().allMatch("USER_DEACTIVATED"::equals));
        call(get("/api/admin/audit?action=NOT_AN_ACTION"), adminToken, null).andExpect(jsonPath("$", hasSize(0)));

        // The filter drop-down lists every action
        call(get("/api/admin/audit/actions"), adminToken, null)
                .andExpect(jsonPath("$", hasSize(AuditAction.values().length)));
    }

    // ---------- moderator dashboard ----------

    @Test
    void aModeratorCannotVerifyOrRejectTheirOwnReport() throws Exception {
        long mine = reportIncident(moderatorToken, "CRIME", "Own place " + unique);
        long adminsOwn = reportIncident(adminToken, "CRIME", "Admin place " + unique);

        // The queue tells the page which incident is the viewer's own
        call(get("/api/moderator/queue?place=" + unique), moderatorToken, null)
                .andExpect(jsonPath("$[?(@.id == " + mine + ")].reportedByMe").value(true));
        call(get("/api/moderator/queue?place=" + unique), moderator2Token, null)
                .andExpect(jsonPath("$[?(@.id == " + mine + ")].reportedByMe").value(false));

        call(post("/api/moderator/incidents/" + mine + "/verify"), moderatorToken, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("You cannot verify or reject your own report. Another moderator must do it."));
        call(post("/api/moderator/incidents/" + mine + "/reject"), moderatorToken, "{\"reason\":\"Not needed\"}")
                .andExpect(status().isForbidden());
        // The older status endpoint (the map's Verify button) cannot be used to get around the rule
        call(patch("/api/incidents/" + mine + "/status?status=VERIFIED"), moderatorToken, null)
                .andExpect(status().isForbidden());
        // An administrator is held to the same rule
        call(post("/api/moderator/incidents/" + adminsOwn + "/verify"), adminToken, null).andExpect(status().isForbidden());

        call(get("/api/incidents/" + mine), null, null).andExpect(jsonPath("$.status").value("PENDING"));

        // Another moderator can verify it
        call(post("/api/moderator/incidents/" + mine + "/verify"), moderator2Token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VERIFIED"));
    }

    @Test
    void rejectNeedsAReasonThatIsStoredAndOnlyPendingIncidentsCanBeDecided() throws Exception {
        long id = reportIncident(memberToken, "CRIME", "Place " + unique);

        call(post("/api/moderator/incidents/" + id + "/reject"), moderatorToken, "{\"reason\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("Please give a short reason"));
        call(post("/api/moderator/incidents/" + id + "/reject"), moderatorToken, "{}")
                .andExpect(status().isBadRequest());
        call(get("/api/incidents/" + id), null, null).andExpect(jsonPath("$.status").value("PENDING"));

        call(post("/api/moderator/incidents/" + id + "/reject"), moderatorToken, "{\"reason\":\"Duplicate report\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        Incident stored = incidentRepository.findById(id).orElseThrow();
        assertEquals("Duplicate report", stored.getRejectionReason());
        call(get("/api/incidents/" + id + "/updates"), null, null)
                .andExpect(jsonPath("$[0].note").value("Duplicate report"));

        // Already decided: no second verify or reject
        call(post("/api/moderator/incidents/" + id + "/verify"), moderator2Token, null).andExpect(status().isBadRequest());
        call(post("/api/moderator/incidents/" + id + "/reject"), moderator2Token, "{\"reason\":\"Again\"}")
                .andExpect(status().isBadRequest());
        call(post("/api/moderator/incidents/999999999/verify"), moderatorToken, null).andExpect(status().isNotFound());
    }

    @Test
    void theQueueShowsOnlyPendingIncidentsAndCanBeFiltered() throws Exception {
        long crime = reportIncident(memberToken, "CRIME", "Seshego " + unique);
        long accident = reportIncident(memberToken, "ACCIDENT", "Polokwane " + unique);
        long decided = reportIncident(memberToken, "CRIME", "Seshego decided " + unique);
        call(post("/api/moderator/incidents/" + decided + "/verify"), moderatorToken, null).andExpect(status().isOk());

        // Only pending ones (the verified one is gone), oldest first
        call(get("/api/moderator/queue?place=" + unique), moderatorToken, null)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(crime))
                .andExpect(jsonPath("$[1].id").value(accident));
        // The queue never tells who reported an incident (only "reportedByMe")
        String queue = call(get("/api/moderator/queue?place=" + unique), moderatorToken, null)
                .andReturn().getResponse().getContentAsString();
        assertFalse(queue.contains(member.getUsername()) || queue.contains("reportedBy\""));

        // Filters: type, place text (any letter case), dates
        call(get("/api/moderator/queue?place=" + unique + "&type=ACCIDENT"), moderatorToken, null)
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(accident));
        call(get("/api/moderator/queue?place=SESHEGO " + unique.toUpperCase()), moderatorToken, null)
                .andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].id").value(crime));
        String today = LocalDate.now().toString();
        String tomorrow = LocalDate.now().plusDays(1).toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        call(get("/api/moderator/queue?place=" + unique + "&from=" + today + "&to=" + today), moderatorToken, null)
                .andExpect(jsonPath("$", hasSize(2)));
        call(get("/api/moderator/queue?place=" + unique + "&from=" + tomorrow), moderatorToken, null)
                .andExpect(jsonPath("$", hasSize(0)));
        call(get("/api/moderator/queue?place=" + unique + "&to=" + yesterday), moderatorToken, null)
                .andExpect(jsonPath("$", hasSize(0)));
        call(get("/api/moderator/queue?type=NOT_A_TYPE"), moderatorToken, null).andExpect(status().isBadRequest());
    }

    @Test
    void anIncidentCanBeAssignedToAModeratorOnly() throws Exception {
        long id = reportIncident(memberToken, "CRIME", "Place " + unique);

        call(get("/api/moderator/moderators"), moderatorToken, null)
                .andExpect(jsonPath("$[?(@.username == '" + moderator2.getUsername() + "')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.username == '" + member.getUsername() + "')]", hasSize(0)));

        call(post("/api/moderator/incidents/" + id + "/assign"), moderatorToken, "{\"moderatorId\":" + moderator2.getId() + "}")
                .andExpect(status().isOk());
        assertEquals(moderator2.getId(), incidentRepository.findById(id).orElseThrow().getAssignedTo().getId());
        call(get("/api/moderator/queue?place=" + unique), moderatorToken, null)
                .andExpect(jsonPath("$[0].assignedTo").value(moderator2.getUsername()));

        // Not a moderator / not a user / a deactivated moderator: refused, and the assignment stays
        call(post("/api/moderator/incidents/" + id + "/assign"), moderatorToken, "{\"moderatorId\":" + member.getId() + "}")
                .andExpect(status().isBadRequest());
        call(post("/api/moderator/incidents/" + id + "/assign"), moderatorToken, "{\"moderatorId\":999999999}")
                .andExpect(status().isNotFound());
        moderator.setActive(false);
        userRepository.save(moderator);
        call(post("/api/moderator/incidents/" + id + "/assign"), moderator2Token, "{\"moderatorId\":" + moderator.getId() + "}")
                .andExpect(status().isBadRequest());
        assertEquals(moderator2.getId(), incidentRepository.findById(id).orElseThrow().getAssignedTo().getId());

        // Remove the assignment
        call(post("/api/moderator/incidents/" + id + "/assign"), moderator2Token, "{\"moderatorId\":null}")
                .andExpect(status().isOk());
        call(get("/api/moderator/queue?place=" + unique), moderator2Token, null)
                .andExpect(jsonPath("$[0].assignedTo").doesNotExist());
        call(post("/api/moderator/incidents/999999999/assign"), moderator2Token, "{\"moderatorId\":null}")
                .andExpect(status().isNotFound());
    }

    @Test
    void theDashboardNumbersIncludeTheAverageTimeToVerify() throws Exception {
        long id = reportIncident(memberToken, "EMERGENCY", "Place " + unique);
        // The report was made 3 hours ago, and is verified now
        Incident incident = incidentRepository.findById(id).orElseThrow();
        incident.setDateTimeReported(java.time.LocalDateTime.now().minusHours(3));
        incidentRepository.save(incident);
        call(post("/api/moderator/incidents/" + id + "/verify"), moderatorToken, null).andExpect(status().isOk());
        assertNotNull(incidentRepository.findById(id).orElseThrow().getVerifiedAt());

        call(get("/api/moderator/stats"), moderatorToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verifiedCount").isNumber())
                .andExpect(jsonPath("$.averageHoursToVerify").isNumber())
                .andExpect(jsonPath("$.pendingTotal").isNumber())
                .andExpect(jsonPath("$.unresolvedByType", hasSize(6)))
                // The verified emergency is still unresolved
                .andExpect(jsonPath("$.unresolvedByType[?(@.key == 'EMERGENCY')].count").value(
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.missingPersons", hasSize(3)))
                .andExpect(jsonPath("$.missingPersons[0].key").value("MISSING"))
                .andExpect(jsonPath("$.missingPersons[2].key").value("CLOSED"));
    }
}
