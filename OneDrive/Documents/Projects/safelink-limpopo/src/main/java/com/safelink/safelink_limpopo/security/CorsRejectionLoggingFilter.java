/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.security;

/**
 *
 * @author matha
 */

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

// Runs just before Spring's CorsFilter (see SecurityConfig). CorsFilter silently answers a
// mismatched Origin with a bare 403 "Invalid CORS request" - correct, but it leaves no trace
// of WHICH origin was rejected. This logs that origin at DEBUG so a CORS_ORIGINS mismatch
// (typo, wrong Netlify subdomain, missing scheme, ...) is easy to spot instead of a silent 403.
public class CorsRejectionLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CorsRejectionLoggingFilter.class);

    private final List<String> allowedOrigins;

    public CorsRejectionLoggingFilter(List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                     @NonNull HttpServletResponse response,
                                     @NonNull FilterChain filterChain) throws ServletException, IOException {
        String origin = request.getHeader("Origin");
        if (origin != null && !allowedOrigins.contains(origin)) {
            log.debug("CORS: '{}' is not in app.cors.allowed-origins {} - rejecting {} {}",
                    origin, allowedOrigins, request.getMethod(), request.getRequestURI());
        }
        filterChain.doFilter(request, response);
    }
}
