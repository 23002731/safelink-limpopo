package com.safelink.safelink_limpopo.entity;

import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Coordinate;
import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;
import java.time.LocalDateTime;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IncidentType incidentType;

    @Column(nullable = false, length = 2000)
    private String description;

    // The place in words ("Village, area or landmark"). NULLABLE on purpose: rows saved before
    // this column existed have no text, and ddl-auto=update cannot add a NOT NULL column to a table with rows.
    @Column(length = 200)
    private String locationText;

    @Column(columnDefinition = "geometry(Point,4326)")
    private Point location;

    @Column(nullable = false)
    private LocalDateTime dateTimeReported;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private IncidentStatus status;

    // Who reported it. NULLABLE on purpose: rows saved before this column existed have no reporter
    // (ddl-auto=update cannot add a NOT NULL column to a table with rows). It is never sent to the public.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by_id")
    private User reportedBy;

    // Moderator dashboard. All three are NULLABLE (old rows have none).
    // The moderator this incident is assigned to
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_id")
    private User assignedTo;

    // When it was verified (used for "average time from report to verification")
    private LocalDateTime verifiedAt;

    // Why it was rejected (a moderator must give a short reason)
    @Column(length = 300)
    private String rejectionReason;

    // Constructors
    public Incident() {
        this.dateTimeReported = LocalDateTime.now();
        this.status = IncidentStatus.PENDING;
    }
    
    public void setCoordinates(double latitude, double longitude) {
    GeometryFactory geometryFactory = new GeometryFactory();
    Coordinate coordinate = new Coordinate(longitude, latitude); // note: x=longitude, y=latitude
    Point point = geometryFactory.createPoint(coordinate);
    point.setSRID(4326);
    this.location = point;
}

    // Getters and Setters

    public String getLocationText() { return locationText; }
    public void setLocationText(String locationText) { this.locationText = locationText; }
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public IncidentType getIncidentType() {
        return incidentType;
    }

    public void setIncidentType(IncidentType incidentType) {
        this.incidentType = incidentType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Point getLocation() {
        return location;
    }

    public void setLocation(Point location) {
        this.location = location;
    }

    public LocalDateTime getDateTimeReported() {
        return dateTimeReported;
    }

    public void setDateTimeReported(LocalDateTime dateTimeReported) {
        this.dateTimeReported = dateTimeReported;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public void setStatus(IncidentStatus status) {
        this.status = status;
    }

    public User getAssignedTo() { return assignedTo; }
    public void setAssignedTo(User assignedTo) { this.assignedTo = assignedTo; }

    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }

    public User getReportedBy() { return reportedBy; }
    public void setReportedBy(User reportedBy) { this.reportedBy = reportedBy; }
}
