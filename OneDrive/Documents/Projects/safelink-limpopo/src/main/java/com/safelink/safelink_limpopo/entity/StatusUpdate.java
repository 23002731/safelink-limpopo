package com.safelink.safelink_limpopo.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * One line in the timeline of a case: who changed the status, when, to what, and why.
 *
 * One table serves both kinds of case. caseType says which one ("INCIDENT" or "MISSING_PERSON")
 * and caseId is the id in that table.
 * newStatus is plain text (not a Java enum) on purpose: the two kinds of case have different
 * status lists, and a plain text column cannot get an enum CHECK constraint that would need updating later.
 * "changedBy" is kept for our own records; the public timeline does not show it.
 */
@Entity
@Table(name = "status_updates")
public class StatusUpdate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String caseType;

    @Column(nullable = false)
    private Long caseId;

    @Column(nullable = false, length = 30)
    private String newStatus;

    @Column(length = 300)
    private String note;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_id")
    private User changedBy;

    @Column(nullable = false)
    private LocalDateTime changedAt = LocalDateTime.now();

    public Long getId() { return id; }

    public String getCaseType() { return caseType; }
    public void setCaseType(String caseType) { this.caseType = caseType; }

    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }

    public String getNewStatus() { return newStatus; }
    public void setNewStatus(String newStatus) { this.newStatus = newStatus; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public User getChangedBy() { return changedBy; }
    public void setChangedBy(User changedBy) { this.changedBy = changedBy; }

    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }
}
