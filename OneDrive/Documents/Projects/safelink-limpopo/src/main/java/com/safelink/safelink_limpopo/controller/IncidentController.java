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
import com.safelink.safelink_limpopo.repository.IncidentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/incidents")

public class IncidentController {
    
    @Autowired
    private IncidentRepository incidentRepository;

    // GET all incidents
    @GetMapping
public List<IncidentResponse> getAllIncidents() {
    return incidentRepository.findAll()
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
    public IncidentResponse createIncident(@Valid @RequestBody IncidentRequest request) {
    Incident incident = new Incident();
    incident.setIncidentType(request.getIncidentType());
    incident.setDescription(request.getDescription());
    incident.setLocationText(request.getLocationText().trim());

    if (request.getLatitude() != null && request.getLongitude() != null) {
        incident.setCoordinates(request.getLatitude(), request.getLongitude());
    }

    Incident saved = incidentRepository.save(incident);
    return new IncidentResponse(saved);
}
    // DELETE an incident
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteIncident(@PathVariable Long id) {
        if (!incidentRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        incidentRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
    
    @PatchMapping("/{id}/status")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public ResponseEntity<IncidentResponse> updateStatus(@PathVariable Long id, @RequestParam com.safelink.safelink_limpopo.entity.IncidentStatus status) {
    return incidentRepository.findById(id)
            .map(incident -> {
                incident.setStatus(status);
                Incident saved = incidentRepository.save(incident);
                return ResponseEntity.ok(new IncidentResponse(saved));
            })
            .orElse(ResponseEntity.notFound().build());
}
}
