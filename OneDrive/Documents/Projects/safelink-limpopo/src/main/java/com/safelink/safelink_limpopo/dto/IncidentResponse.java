/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;

/**
 *
 * @author matha
 */

import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.IncidentStatus;
import java.time.LocalDateTime;

public class IncidentResponse {
   
    private Long id;
    private IncidentType incidentType;
    private String description;
    private String locationText;
    private Double latitude;
    private Double longitude;
    private LocalDateTime dateTimeReported;
    private IncidentStatus status;
    
    public IncidentResponse(Incident incident) {
        this.id = incident.getId();
        this.incidentType = incident.getIncidentType();
        this.description = incident.getDescription();
        this.locationText = incident.getLocationText();
        this.dateTimeReported = incident.getDateTimeReported();
        this.status = incident.getStatus();
        if (incident.getLocation() != null) {
            this.latitude = incident.getLocation().getY();
            this.longitude = incident.getLocation().getX();
        }
    }
    
    public Long getId() { return id; }
    public IncidentType getIncidentType() { return incidentType; }
    public String getDescription() { return description; }
    public String getLocationText() { return locationText; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public LocalDateTime getDateTimeReported() { return dateTimeReported; }
    public IncidentStatus getStatus() { return status; }
}
