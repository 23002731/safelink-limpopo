/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.entity;

/**
 *
 * @author matha
 */

import jakarta.persistence.*;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Coordinate;
import java.time.LocalDateTime;

@Entity
@Table(name = "missing_person_cases")

public class MissingPersonCase {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String fullName;

    private Integer age;

    @Column(length = 2000)
    private String description;

    // The place in words ("Village, area or landmark"). NULLABLE on purpose: rows saved before
    // this column existed have no text, and ddl-auto=update cannot add a NOT NULL column to a table with rows.
    @Column(length = 200)
    private String lastSeenPlace;
    
    @Column(columnDefinition = "geometry(Point,4326)")
    private Point lastSeenLocation;

    @Column(nullable = false)
    private LocalDateTime lastSeenDateTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MissingPersonStatus status;

    @Column(nullable = false)
    private LocalDateTime dateReported;

    // Who reported the case. NULLABLE on purpose (old rows have none). It is never sent to the public.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reported_by_id")
    private User reportedBy;

    public MissingPersonCase() {
        this.status = MissingPersonStatus.MISSING;
        this.dateReported = LocalDateTime.now();
    }
    
    public void setLastSeenCoordinates(double latitude, double longitude) {
        GeometryFactory geometryFactory = new GeometryFactory();
        Coordinate coordinate = new Coordinate(longitude, latitude);
        Point point = geometryFactory.createPoint(coordinate);
        point.setSRID(4326);
        this.lastSeenLocation = point;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLastSeenPlace() { return lastSeenPlace; }
    public void setLastSeenPlace(String lastSeenPlace) { this.lastSeenPlace = lastSeenPlace; }

    public Point getLastSeenLocation() { return lastSeenLocation; }
    public void setLastSeenLocation(Point lastSeenLocation) { this.lastSeenLocation = lastSeenLocation; }

    public LocalDateTime getLastSeenDateTime() { return lastSeenDateTime; }
    public void setLastSeenDateTime(LocalDateTime lastSeenDateTime) { this.lastSeenDateTime = lastSeenDateTime; }

    public MissingPersonStatus getStatus() { return status; }
    public void setStatus(MissingPersonStatus status) { this.status = status; }

    public LocalDateTime getDateReported() { return dateReported; }
    public void setDateReported(LocalDateTime dateReported) { this.dateReported = dateReported; }

    public User getReportedBy() { return reportedBy; }
    public void setReportedBy(User reportedBy) { this.reportedBy = reportedBy; }
    
}
