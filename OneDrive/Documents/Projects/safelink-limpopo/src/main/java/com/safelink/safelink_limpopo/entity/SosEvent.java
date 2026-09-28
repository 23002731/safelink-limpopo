package com.safelink.safelink_limpopo.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * A record that the user pressed SOS. It is used for the history list and the
 * "a few SOS per hour" limit. The message is NOT stored. The location is stored
 * only if the user chose to share it (otherwise both are null).
 */
@Entity
@Table(name = "sos_events")
public class SosEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    // How many trusted contacts were emailed successfully
    @Column(nullable = false)
    private int numberSent;

    private Double latitude;
    private Double longitude;

    public SosEvent() { }

    public SosEvent(User user, LocalDateTime createdAt, int numberSent, Double latitude, Double longitude) {
        this.user = user;
        this.createdAt = createdAt;
        this.numberSent = numberSent;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public int getNumberSent() { return numberSent; }

    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }

    /** Removes the saved location (used when the user deletes their history). */
    public void clearLocation() {
        this.latitude = null;
        this.longitude = null;
    }
}
