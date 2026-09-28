package com.safelink.safelink_limpopo.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * "This person has been found" / "Help was received", sent by an ordinary user.
 * It is only a request: nothing changes on the case until a moderator confirms it
 * by setting the new status. Then the request is marked handled = true.
 * Same caseType / caseId idea as in StatusUpdate.
 */
@Entity
@Table(name = "confirmation_requests")
public class ConfirmationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String caseType;

    @Column(nullable = false)
    private Long caseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by_id")
    private User requestedBy;

    @Column(nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    // false = a moderator has not looked at it yet
    @Column(nullable = false)
    private boolean handled = false;

    public Long getId() { return id; }

    public String getCaseType() { return caseType; }
    public void setCaseType(String caseType) { this.caseType = caseType; }

    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }

    public User getRequestedBy() { return requestedBy; }
    public void setRequestedBy(User requestedBy) { this.requestedBy = requestedBy; }

    public LocalDateTime getRequestedAt() { return requestedAt; }
    public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }

    public boolean isHandled() { return handled; }
    public void setHandled(boolean handled) { this.handled = handled; }
}
