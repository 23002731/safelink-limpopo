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
import com.safelink.safelink_limpopo.dto.MissingPersonRequest;
import com.safelink.safelink_limpopo.dto.MissingPersonResponse;
import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/missing-persons")

public class MissingPersonController {
  
    @Autowired
    private MissingPersonCaseRepository missingPersonCaseRepository;

    @GetMapping
    public List<MissingPersonResponse> getAllCases() {
        return missingPersonCaseRepository.findAll()
                .stream()
                .map(MissingPersonResponse::new)
                .collect(Collectors.toList());
    }

  @GetMapping("/{id}")
    public ResponseEntity<MissingPersonResponse> getCaseById(@PathVariable Long id) {
        return missingPersonCaseRepository.findById(id)
                .map(c -> ResponseEntity.ok(new MissingPersonResponse(c)))
                .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public MissingPersonResponse createCase(@Valid @RequestBody MissingPersonRequest request) {
        MissingPersonCase missingPersonCase = new MissingPersonCase();
        missingPersonCase.setFullName(request.getFullName());
        missingPersonCase.setAge(request.getAge());
        missingPersonCase.setDescription(request.getDescription());
        missingPersonCase.setLastSeenPlace(request.getLastSeenPlace().trim());
        missingPersonCase.setLastSeenDateTime(LocalDateTime.parse(request.getLastSeenDateTime()));

        if (request.getLastSeenLatitude() != null && request.getLastSeenLongitude() != null) {
            missingPersonCase.setLastSeenCoordinates(request.getLastSeenLatitude(), request.getLastSeenLongitude());
        }

        MissingPersonCase saved = missingPersonCaseRepository.save(missingPersonCase);
        return new MissingPersonResponse(saved);
    }
    
    @PatchMapping("/{id}/status")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public ResponseEntity<MissingPersonResponse> updateStatus(@PathVariable Long id, @RequestParam com.safelink.safelink_limpopo.entity.MissingPersonStatus status) {
    return missingPersonCaseRepository.findById(id)
            .map(c -> {
                c.setStatus(status);
                MissingPersonCase saved = missingPersonCaseRepository.save(c);
                return ResponseEntity.ok(new MissingPersonResponse(saved));
            })
            .orElse(ResponseEntity.notFound().build());
}
}
