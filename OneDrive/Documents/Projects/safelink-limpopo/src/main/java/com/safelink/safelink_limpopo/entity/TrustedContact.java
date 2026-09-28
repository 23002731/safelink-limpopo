package com.safelink.safelink_limpopo.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Someone the user trusts. When the user presses SOS (or shares their location),
 * these are the people who get the email. Each contact belongs to ONE user.
 */
@Entity
@Table(name = "trusted_contacts")
public class TrustedContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The owner. Every read/update/delete must check this is the logged-in user.
    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ContactRelationship relationship;

    // Stored in international form, for example +27821234567 (see PhoneRules)
    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false)
    private String email;

    // SHA-256 hash of the secret in the "remove me" link we email to the contact.
    // Like AuthToken, we never store the secret itself.
    @Column(length = 64, unique = true)
    private String removeTokenHash;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public TrustedContact() { }

    public TrustedContact(User user) { this.user = user; }

    public Long getId() { return id; }
    public User getUser() { return user; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public ContactRelationship getRelationship() { return relationship; }
    public void setRelationship(ContactRelationship relationship) { this.relationship = relationship; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getRemoveTokenHash() { return removeTokenHash; }
    public void setRemoveTokenHash(String removeTokenHash) { this.removeTokenHash = removeTokenHash; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
