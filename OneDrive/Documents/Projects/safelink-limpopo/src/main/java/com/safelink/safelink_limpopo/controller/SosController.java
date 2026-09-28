package com.safelink.safelink_limpopo.controller;

import com.safelink.safelink_limpopo.dto.NotifyResponse;
import com.safelink.safelink_limpopo.dto.ShareLocationRequest;
import com.safelink.safelink_limpopo.dto.SosHistoryItem;
import com.safelink.safelink_limpopo.dto.SosRequest;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.SosService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * SOS, SOS history and "Share my location". All of them work only for the logged-in user.
 * SOS emails trusted contacts ONLY: it never contacts the police or an ambulance.
 */
@RestController
@RequestMapping("/api")
public class SosController {

    @Autowired
    private SosService sosService;

    @Autowired
    private UserRepository userRepository;

    private User currentUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElseThrow();
    }

    // Body is optional: {latitude?, longitude?, message?}
    @PostMapping("/sos")
    public NotifyResponse sos(@Valid @RequestBody(required = false) SosRequest request, Authentication authentication) {
        SosRequest body = request != null ? request : new SosRequest(null, null, null);
        return sosService.sendSos(currentUser(authentication), body.latitude(), body.longitude(), body.message());
    }

    @GetMapping("/sos")
    public List<SosHistoryItem> history(Authentication authentication) {
        return sosService.history(currentUser(authentication)).stream().map(SosHistoryItem::new).toList();
    }

    @DeleteMapping("/sos")
    public Map<String, String> deleteHistory(Authentication authentication) {
        sosService.deleteHistory(currentUser(authentication));
        return Map.of("message", "Your SOS history was deleted.");
    }

    // One-time message to chosen contacts. The location is used for the email and then forgotten.
    @PostMapping("/share-location")
    public NotifyResponse shareLocation(@Valid @RequestBody ShareLocationRequest request, Authentication authentication) {
        return sosService.shareLocation(currentUser(authentication),
                request.latitude(), request.longitude(), request.contactIds());
    }
}
