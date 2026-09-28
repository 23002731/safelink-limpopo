package com.safelink.safelink_limpopo.controller;

import com.safelink.safelink_limpopo.dto.ContactRequest;
import com.safelink.safelink_limpopo.dto.ContactResponse;
import com.safelink.safelink_limpopo.entity.TrustedContact;
import com.safelink.safelink_limpopo.entity.User;
import com.safelink.safelink_limpopo.repository.TrustedContactRepository;
import com.safelink.safelink_limpopo.repository.UserRepository;
import com.safelink.safelink_limpopo.service.EmailService;
import com.safelink.safelink_limpopo.service.TokenService;
import com.safelink.safelink_limpopo.validation.PhoneRules;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

/**
 * A logged-in user's trusted contacts.
 * EVERY endpoint works only on the contacts of the logged-in user: a contact is always looked up
 * with its owner (findByIdAndUser). Someone else's contact answers "not found", the same as a
 * contact that does not exist, so it does not even reveal that it exists.
 */
@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private static final int MAX_CONTACTS = 5;

    @Autowired
    private TrustedContactRepository contactRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EmailService emailService;

    // The logged-in user, taken from the JWT (never from the request body)
    private User currentUser(Authentication authentication) {
        return userRepository.findByUsername(authentication.getName()).orElseThrow();
    }

    // Finds a contact ONLY if it belongs to this user
    private TrustedContact ownContact(Long id, User user) {
        return contactRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contact not found"));
    }

    @GetMapping
    public List<ContactResponse> list(Authentication authentication) {
        return contactRepository.findByUserOrderByIdAsc(currentUser(authentication))
                .stream().map(ContactResponse::new).toList();
    }

    @GetMapping("/{id}")
    public ContactResponse get(@PathVariable Long id, Authentication authentication) {
        return new ContactResponse(ownContact(id, currentUser(authentication)));
    }

    @PostMapping
    @Transactional
    @ResponseStatus(HttpStatus.CREATED)
    public ContactResponse add(@Valid @RequestBody ContactRequest request, Authentication authentication) {
        User user = currentUser(authentication);
        if (contactRepository.countByUser(user) >= MAX_CONTACTS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You can have up to " + MAX_CONTACTS + " trusted contacts. Remove one first.");
        }

        TrustedContact contact = new TrustedContact(user);
        copyFields(contact, request);
        String rawToken = giveNewRemoveLink(contact);
        contactRepository.save(contact);

        emailService.sendContactAddedEmail(contact.getEmail(), contact.getName(), user.getUsername(), rawToken);
        return new ContactResponse(contact);
    }

    @PutMapping("/{id}")
    @Transactional
    public ContactResponse update(@PathVariable Long id, @Valid @RequestBody ContactRequest request,
                                  Authentication authentication) {
        User user = currentUser(authentication);
        TrustedContact contact = ownContact(id, user);

        boolean emailChanged = !contact.getEmail().equalsIgnoreCase(request.email());
        copyFields(contact, request);
        String rawToken = emailChanged ? giveNewRemoveLink(contact) : null;
        contactRepository.save(contact);

        // A different email address = a different person, so they are told and get their own remove link
        if (emailChanged) {
            emailService.sendContactAddedEmail(contact.getEmail(), contact.getName(), user.getUsername(), rawToken);
        }
        return new ContactResponse(contact);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public Map<String, String> delete(@PathVariable Long id, Authentication authentication) {
        contactRepository.delete(ownContact(id, currentUser(authentication)));
        return Map.of("message", "Contact deleted");
    }

    /**
     * PUBLIC (no login): the contact clicked the "remove me" link in their email.
     * The secret token in the link is the proof; only its hash is stored.
     */
    @PostMapping("/remove-me")
    @Transactional
    public Map<String, String> removeMe(@RequestParam(required = false) String token) {
        TrustedContact contact = (token == null || token.isBlank()) ? null
                : contactRepository.findByRemoveTokenHash(TokenService.hash(token.trim())).orElse(null);
        if (contact == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This link is not valid, or you have already been removed.");
        }
        contactRepository.delete(contact);
        return Map.of("message", "You have been removed as a trusted contact. You will not get any more messages.");
    }

    private void copyFields(TrustedContact contact, ContactRequest request) {
        contact.setName(request.name().trim());
        contact.setRelationship(request.relationship());
        contact.setPhone(PhoneRules.normalize(request.phone()));   // already checked by @SouthAfricanCell
        contact.setEmail(request.email().trim());
    }

    // Makes a new secret for the contact's "remove me" link. Returns the RAW secret (to email); only its hash is saved.
    private String giveNewRemoveLink(TrustedContact contact) {
        String rawToken = TokenService.newRawToken();
        contact.setRemoveTokenHash(TokenService.hash(rawToken));
        return rawToken;
    }
}
