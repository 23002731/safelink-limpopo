/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo;

/**
 *
 * @author matha
 */

import com.safelink.safelink_limpopo.controller.AuthController;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.security.CustomUserDetailsService;
import com.safelink.safelink_limpopo.security.JwtUtil;
import com.safelink.safelink_limpopo.security.SecurityConfig;
import com.safelink.safelink_limpopo.service.EmailService;
import com.safelink.safelink_limpopo.service.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Slice test for the CORS behaviour of SecurityConfig, using a fixed CORS_ORIGINS list so
// it doesn't depend on a real database (login/business logic is covered elsewhere).
@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:5173,https://bespoke-bienenstitch-81f66b.netlify.app")
public class CorsConfigTest {

    @Autowired
    private MockMvc mockMvc;

    // AuthController's own dependencies - unused here, just needed for the context to start
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private PasswordEncoder passwordEncoder;
    @MockitoBean private AuthenticationManager authenticationManager;
    @MockitoBean private JwtUtil jwtUtil;
    @MockitoBean private CustomUserDetailsService userDetailsService;
    @MockitoBean private TokenService tokenService;
    @MockitoBean private EmailService emailService;

    @Test
    void preflightFromAnOriginInCorsOriginsIsAllowed() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                .header("Origin", "https://bespoke-bienenstitch-81f66b.netlify.app")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin",
                        "https://bespoke-bienenstitch-81f66b.netlify.app"));
    }

    @Test
    void preflightFromAnOriginNotInCorsOriginsIs403() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                .header("Origin", "https://not-an-allowed-origin.example.com")
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
