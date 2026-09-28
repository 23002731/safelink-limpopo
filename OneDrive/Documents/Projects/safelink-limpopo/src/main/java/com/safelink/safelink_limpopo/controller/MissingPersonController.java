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
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.MissingPersonCaseRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.OutcomeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OutcomeService outcomeService;

    @GetMapping
    public List<MissingPersonResponse> getAllCases() {
        return missingPersonCaseRepository.findAll()
                .stream()
                .map(MissingPersonResponse::new)
                .collect(Collectors.toList());
    }

    // The cases the logged-in user reported ("My reports"), newest first.
    // The exact path "/mine" wins over "/{id}", so it is not read as an id.
    @GetMapping("/mine")
    public List<MissingPersonResponse> getMyCases(Authentication authentication) {
        User me = userRepository.findByUsername(authentication.getName()).orElseThrow();
        return missingPersonCaseRepository.findByReportedByOrderByDateReportedDesc(me)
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
    public MissingPersonResponse createCase(@Valid @RequestBody MissingPersonRequest request, Authentication authentication) {
        MissingPersonCase missingPersonCase = new MissingPersonCase();
        missingPersonCase.setFullName(request.getFullName());
        missingPersonCase.setAge(request.getAge());
        missingPersonCase.setDescription(request.getDescription());
        missingPersonCase.setLastSeenPlace(request.getLastSeenPlace().trim());
        missingPersonCase.setLastSeenDateTime(LocalDateTime.parse(request.getLastSeenDateTime()));
        // Remember who reported it (used by "My reports"; never sent to the public)
        missingPersonCase.setReportedBy(userRepository.findByUsername(authentication.getName()).orElse(null));

        if (request.getLastSeenLatitude() != null && request.getLastSeenLongitude() != null) {
            missingPersonCase.setLastSeenCoordinates(request.getLastSeenLatitude(), request.getLastSeenLongitude());
        }

        MissingPersonCase saved = missingPersonCaseRepository.save(missingPersonCase);
        return new MissingPersonResponse(saved);
    }

    // The older status endpoint. It still works; it now also writes a line to the timeline (without a note).
    @PatchMapping("/{id}/status")
@PreAuthorize("hasAnyRole('MODERATOR', 'ADMIN')")
public ResponseEntity<MissingPersonResponse> updateStatus(@PathVariable Long id, @RequestParam com.safelink.safelink_limpopo.entity.MissingPersonStatus status, Authentication authentication) {
    User me = userRepository.findByUsername(authentication.getName()).orElseThrow();
    return ResponseEntity.ok(new MissingPersonResponse(outcomeService.changeMissingPerson(id, status, null, me)));
}
}
