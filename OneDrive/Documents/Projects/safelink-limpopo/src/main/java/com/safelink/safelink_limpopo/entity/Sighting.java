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
@Table(name = "sightings")

public class Sighting {
    
   @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "missing_person_case_id", nullable = false)
    private MissingPersonCase missingPersonCase;

    @Column(length = 2000)
    private String description;

    @Column(columnDefinition = "geometry(Point,4326)")
    private Point sightingLocation;

    @Column(nullable = false)
    private LocalDateTime sightingDateTime;
    
     @Column(nullable = false)
    private LocalDateTime dateReported;

    public Sighting() {
        this.dateReported = LocalDateTime.now();
    }

    public void setSightingCoordinates(double latitude, double longitude) {
        GeometryFactory geometryFactory = new GeometryFactory();
        Coordinate coordinate = new Coordinate(longitude, latitude);
        Point point = geometryFactory.createPoint(coordinate);
        point.setSRID(4326);
        this.sightingLocation = point;
    }
    
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public MissingPersonCase getMissingPersonCase() { return missingPersonCase; }
    public void setMissingPersonCase(MissingPersonCase missingPersonCase) { this.missingPersonCase = missingPersonCase; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Point getSightingLocation() { return sightingLocation; }
    public void setSightingLocation(Point sightingLocation) { this.sightingLocation = sightingLocation; }

    public LocalDateTime getSightingDateTime() { return sightingDateTime; }
    public void setSightingDateTime(LocalDateTime sightingDateTime) { this.sightingDateTime = sightingDateTime; }

    public LocalDateTime getDateReported() { return dateReported; }
    public void setDateReported(LocalDateTime dateReported) { this.dateReported = dateReported; }
    
}
