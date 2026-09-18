/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;
import com.safelink.safelink_limpopo.entity.IncidentType;

/**
 *
 * @author matha
 */
public class IncidentRequest {
    
    private IncidentType incidentType;
    private String description;
    private Double latitude;
    private Double longitude;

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

    public Double getLatitude() {
        return latitude;
    }
    
    public void setLatitude(Double latitude) {
    this.latitude = latitude;
}
    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }

    public Double getLongitude() {
    return longitude;
}
}
