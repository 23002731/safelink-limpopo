/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.controller;

/**
 *
 * @author matha
 */

import jakarta.validation.Valid;
import com.safelink.safelink_limpopo.dto.IncidentResponse;
import java.util.stream.Collectors;
import com.safelink.safelink_limpopo.dto.IncidentRequest;
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.OutcomeService;
import com.safelink.safelink_limpopo.service.StatsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/incidents")

public class IncidentController {

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OutcomeService outcomeService;

    // GET all incidents (public list and map).
    // Incidents of the hidden type (SCHOOL_SAFETY) are left out: they only count in the statistics totals.
    @GetMapping
public List<IncidentResponse> getAllIncidents() {
    return incidentRepository.findAll()
            .stream()
            .filter(incident -> !StatsService.HIDDEN_TYPE.equals(incident.getIncidentType().name()))
            .map(IncidentResponse::new)
            .collect(Collectors.toList());
}

// GET the incidents the logged-in user reported ("My reports"), newest first.
// This path is written before "/{id}" and Spring always prefers the exact path, so "mine" is not read as an id.
@GetMapping("/mine")
public List<IncidentResponse> getMyIncidents(Authentication authentication) {
    User me = userRepository.findByUsername(authentication.getName()).orElseThrow();
    return incidentRepository.findByReportedByOrderByDateTimeReportedDesc(me)
            .stream()
            .map(IncidentResponse::new)
            .collect(Collectors.toList());
}

//GET a single incident by id
@GetMapping("/{id}")
public ResponseEntity<IncidentResponse> getIncidentById(@PathVariable Long id) {
    return incidentRepository.findById(id)
            .map(incident -> ResponseEntity.ok(new IncidentResponse(incident)))
            .orElse(ResponseEntity.notFound().build());
}

    // POST create a new incident
   @PostMapping
    public IncidentResponse createIncident(@Valid @RequestBody IncidentRequest request, Authentication authentication) {
    Incident incident = new Incident();
    incident.setIncidentType(request.getIncidentType());
    incident.setDescription(request.getDescription());
    incident.setLocationText(request.getLocationText().trim());
    // Remember who reported it (used by "My reports"; never sent to the public)
    incident.setReportedBy(userRepository.findByUsername(authentication.getName()).orElse(null));

    if (request.getLatitude() != null && request.getLongitude() != null) {
        incident.setCoordinates(request.getLatitude(), request.getLongitude());
    }

    Incident saved = incidentRepository.save(incident);
    return new IncidentResponse(saved);
}
    // DELETE an incident (ADMIN only: SecurityConfig checks the address, @PreAuthorize checks again here)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteIncident(@PathVariable Long id) {
        if (!incidentRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        incidentRepository.deleteById(id);
        outcomeService.deleteRelated(OutcomeService.INCIDENT, id);   // its timeline and requests go too
        return ResponseEntity.noContent().build();
    }

    // The older status endpoint (the Verify button on the map uses it). It still works;
    // it now also writes a line to the timeline (without a note).
    @PatchMapping("/{id}/status")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public ResponseEntity<IncidentResponse> updateStatus(@PathVariable Long id, @RequestParam com.safelink.safelink_limpopo.entity.IncidentStatus status, Authentication authentication) {
    User me = userRepository.findByUsername(authentication.getName()).orElseThrow();
    return ResponseEntity.ok(new IncidentResponse(outcomeService.changeIncident(id, status, null, me)));
}
}
