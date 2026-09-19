/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;

/**
 *
 * @author matha
 */
public class SightingRequest {
    
    private String description;
    private Double latitude;
    private Double longitude;
    private String sightingDateTime;

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getSightingDateTime() { return sightingDateTime; }
    public void setSightingDateTime(String sightingDateTime) { this.sightingDateTime = sightingDateTime; }
    
}
