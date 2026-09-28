package com.safelink.safelink_limpopo;

import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.CustomUserDetailsService;
import com.safelink.safelink_limpopo.security.JwtUtil;
import com.safelink.safelink_limpopo.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests for deployment: only an ADMIN may delete, the health check is public,
 * and email links stay out of the log by default.
 *
 * - @Transactional: every test is rolled back, so no test data is left in the database.
 * - @MockitoBean EmailService: no real email can be sent.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DeleteAndHealthTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private IncidentRepository incidentRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtUtil jwtUtil;
    @Autowired private CustomUserDetailsService userDetailsService;
    @Autowired private Environment environment;

    @MockitoBean private EmailService emailService;

    private String adminToken;
    private String moderatorToken;
    private String memberToken;

    @BeforeEach
    void setUp() {
        adminToken = tokenFor(saveUser(Role.ADMIN));
        moderatorToken = tokenFor(saveUser(Role.MODERATOR));
        memberToken = tokenFor(saveUser(Role.COMMUNITY_MEMBER));
    }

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

    private long saveIncident() {
        Incident incident = new Incident();
        incident.setIncidentType(IncidentType.CRIME);
        incident.setDescription("Something happened here");
        incident.setLocationText("Delete test " + UUID.randomUUID());
        incident.setDateTimeReported(java.time.LocalDateTime.now());
        incident.setStatus(com.safelink.safelink_limpopo.entity.IncidentStatus.PENDING);
        return incidentRepository.save(incident).getId();
    }

    @Test
    void onlyAnAdminMayDeleteAnIncident() throws Exception {
        long id = saveIncident();

        // Not logged in, community member and moderator are all refused (403) and nothing is deleted
        mockMvc.perform(delete("/api/incidents/" + id)).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/incidents/" + id).header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/incidents/" + id).header("Authorization", "Bearer " + moderatorToken))
                .andExpect(status().isForbidden());
        assertTrue(incidentRepository.existsById(id));

        // The administrator can delete it
        mockMvc.perform(delete("/api/incidents/" + id).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
        assertFalse(incidentRepository.existsById(id));
    }

    @Test
    void onlyAnAdminMayDeleteMissingPersonCasesAndSightings() throws Exception {
        // The server refuses these before it even looks for the case, so the ids do not need to exist
        String[] paths = {"/api/missing-persons/999999999", "/api/missing-persons/999999999/sightings/999999999"};
        for (String path : paths) {
            mockMvc.perform(delete(path)).andExpect(status().isForbidden());
            mockMvc.perform(delete(path).header("Authorization", "Bearer " + memberToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(delete(path).header("Authorization", "Bearer " + moderatorToken))
                    .andExpect(status().isForbidden());
            // An administrator gets past the security check (there is simply nothing to delete)
            int adminStatus = mockMvc.perform(delete(path).header("Authorization", "Bearer " + adminToken))
                    .andReturn().getResponse().getStatus();
            assertNotEquals(403, adminStatus, "an administrator must not be refused");
            assertNotEquals(401, adminStatus);
        }
    }

    @Test
    void healthCheckIsPublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void emailLinksAreHiddenFromTheLogByDefault() {
        // Nothing sets SAFELINK_DEV_SHOW_LINKS in the tests, so the default must be false
        assertEquals("false", environment.getProperty("safelink.dev.show-links"));
    }
}
