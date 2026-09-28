package com.safelink.safelink_limpopo;

import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the Missing persons LIST endpoint and the "report a case, then look at the list" flow.
 *
 * - @Transactional: every test is rolled back, so NO test data is left in the database.
 * - The list is compared by a unique name, so other rows in the database do not matter.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MissingPersonListTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private MissingPersonCaseRepository caseRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CustomUserDetailsService userDetailsService;

    private String token;
    private String uniqueName;

    @BeforeEach
    void setUp() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        uniqueName = "Test Person " + unique;

        User user = new User();
        user.setUsername("test_" + unique);
        user.setEmail("test_" + unique + "@example.test");
        user.setPassword(passwordEncoder.encode("Str0ng!Pass"));
        user.setEmailVerified(true);
        userRepository.save(user);
        token = jwtUtil.generateToken(userDetailsService.loadUserByUsername(user.getUsername()));
    }

    private String reportJson(String name, String place) {
        return "{\"fullName\":\"" + name + "\",\"age\":12,\"description\":\"Red jacket\","
                + "\"lastSeenPlace\":\"" + place + "\",\"lastSeenDateTime\":\"2026-09-01T10:00\"}";
    }

    // The way a browser reports a case
    private void report(String name, String place) throws Exception {
        mockMvc.perform(post("/api/missing-persons")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reportJson(name, place)))
                .andExpect(status().isOk());
    }

    @Test
    void listReturnsACaseWithItsPlaceTextAndPlainTextDates() throws Exception {
        report(uniqueName, "Mokopane bus stop");

        mockMvc.perform(get("/api/missing-persons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')].lastSeenPlace").value("Mokopane bus stop"))
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')].status").value("MISSING"))
                // The frontend sorts and shows these as text, so they must not be number arrays
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')].dateReported").value(
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.instanceOf(String.class))))
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')].lastSeenDateTime").value(
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.instanceOf(String.class))));
    }

    @Test
    void listIsPublicAndDoesNotNeedALogin() throws Exception {
        mockMvc.perform(get("/api/missing-persons")).andExpect(status().isOk());
    }

    @Test
    void listDoesNotHideOldCasesThatHaveNoPlaceText() throws Exception {
        // An "old" row saved before the place column existed: the text is null
        MissingPersonCase old = new MissingPersonCase();
        old.setFullName(uniqueName);
        old.setLastSeenDateTime(LocalDateTime.now().minusDays(30));
        caseRepository.save(old);

        mockMvc.perform(get("/api/missing-persons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')]").exists())
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')].lastSeenPlace").value(
                        org.hamcrest.Matchers.contains((Object) null)));
    }

    @Test
    void reportThenListShowsTheNewCaseAlongsideOldOnes() throws Exception {
        // One old case (no place text), then a new one reported through the API
        MissingPersonCase old = new MissingPersonCase();
        old.setFullName(uniqueName + " OLD");
        old.setLastSeenDateTime(LocalDateTime.now().minusDays(30));
        old.setDateReported(LocalDateTime.now().minusDays(29));
        caseRepository.save(old);

        report(uniqueName + " NEW", "Marble Hall");

        // Both are in the list, and the new one has the latest dateReported (the page shows newest first)
        String list = mockMvc.perform(get("/api/missing-persons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + " OLD')]").exists())
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + " NEW')]").exists())
                .andReturn().getResponse().getContentAsString();

        String newReported = com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(
                list, "$[?(@.fullName == '" + uniqueName + " NEW')].dateReported").get(0);
        String oldReported = com.jayway.jsonpath.JsonPath.<java.util.List<String>>read(
                list, "$[?(@.fullName == '" + uniqueName + " OLD')].dateReported").get(0);
        org.junit.jupiter.api.Assertions.assertTrue(newReported.compareTo(oldReported) > 0,
                "the new case must sort before the old one (newest first)");
    }

    @Test
    void aFailedReportSaysWhyAndDoesNotAppearInTheList() throws Exception {
        // No place text: the API answers 400 with the field that is wrong
        mockMvc.perform(post("/api/missing-persons")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"" + uniqueName + "\",\"lastSeenDateTime\":\"2026-09-01T10:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.lastSeenPlace").value("Village, area or landmark is required"));

        mockMvc.perform(get("/api/missing-persons"))
                .andExpect(jsonPath("$[?(@.fullName == '" + uniqueName + "')]").isEmpty());
    }
}
