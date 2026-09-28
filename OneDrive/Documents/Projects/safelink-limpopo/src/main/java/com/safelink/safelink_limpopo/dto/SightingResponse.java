/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;

/**
 *
 * @author matha
 */
import com.safelink.safelink_limpopo.entity.Sighting;
import java.time.LocalDateTime;

public class SightingResponse {
    
     private Long id;
    private Long missingPersonCaseId;
    private String description;
    private String locationText;
    private Double latitude;
    private Double longitude;
    private LocalDateTime sightingDateTime;
    private LocalDateTime dateReported;

    public SightingResponse(Sighting s) {
        this.id = s.getId();
        this.missingPersonCaseId = s.getMissingPersonCase().getId();
        this.description = s.getDescription();
        this.locationText = s.getLocationText();
        this.sightingDateTime = s.getSightingDateTime();
        this.dateReported = s.getDateReported();
         if (s.getSightingLocation() != null) {
            this.latitude = s.getSightingLocation().getY();
            this.longitude = s.getSightingLocation().getX();
        }
    }

    public Long getId() { return id; }
    public Long getMissingPersonCaseId() { return missingPersonCaseId; }
    public String getDescription() { return description; }
    public String getLocationText() { return locationText; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public LocalDateTime getSightingDateTime() { return sightingDateTime; }
    public LocalDateTime getDateReported() { return dateReported; }
    
}
