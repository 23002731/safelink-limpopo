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
import com.safelink.safelink_limpopo.dto.SightingRequest;
import com.safelink.safelink_limpopo.dto.SightingResponse;
import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.Sighting;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import com.safelink.safelink_limpopo.repository.SightingRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;


@RestController
@RequestMapping("/api/missing-persons/{caseId}/sightings")

public class SightingController {
    
    @Autowired
    private SightingRepository sightingRepository;

    @Autowired
    private MissingPersonCaseRepository missingPersonCaseRepository;

    @GetMapping
    public ResponseEntity<List<SightingResponse>> getSightingsForCase(@PathVariable Long caseId) {
        if (!missingPersonCaseRepository.existsById(caseId)) {
            return ResponseEntity.notFound().build();
        }
        List<SightingResponse> sightings = sightingRepository.findByMissingPersonCaseId(caseId)
                .stream()
                .map(SightingResponse::new)
                .collect(Collectors.toList());
        return ResponseEntity.ok(sightings);
    }
    
    
     @PostMapping
    public ResponseEntity<SightingResponse> reportSighting(@PathVariable Long caseId,@Valid @RequestBody SightingRequest request) {
        MissingPersonCase missingPersonCase = missingPersonCaseRepository.findById(caseId).orElse(null);
        if (missingPersonCase == null) {
            return ResponseEntity.notFound().build();
        }

        Sighting sighting = new Sighting();
        sighting.setMissingPersonCase(missingPersonCase);
        sighting.setDescription(request.getDescription());
        sighting.setLocationText(request.getLocationText().trim());
        sighting.setSightingDateTime(LocalDateTime.parse(request.getSightingDateTime()));

        if (request.getLatitude() != null && request.getLongitude() != null) {
            sighting.setSightingCoordinates(request.getLatitude(), request.getLongitude());
        }

        Sighting saved = sightingRepository.save(sighting);
        return ResponseEntity.ok(new SightingResponse(saved));
    }
}
