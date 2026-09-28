/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;

/**
 *
 * @author matha
 */



import jakarta.validation.constraints.*;
import com.safelink.safelink_limpopo.validation.LimpopoBounds;
public class SightingRequest {
    
 @NotBlank(message = "Description is required")
    @Size(min = 10, max = 2000, message = "Description must be between 10 and 2000 characters")
    private String description;

    // The place in words. It is required for a new report; the map pin (latitude/longitude) stays optional.
    @NotBlank(message = "Village, area or landmark is required")
    @Size(max = 200, message = "Village, area or landmark must be 200 characters or fewer")
    private String locationText;

    @DecimalMin(value = LimpopoBounds.MIN_LATITUDE, message = LimpopoBounds.MESSAGE)
    @DecimalMax(value = LimpopoBounds.MAX_LATITUDE, message = LimpopoBounds.MESSAGE)
    private Double latitude;

    @DecimalMin(value = LimpopoBounds.MIN_LONGITUDE, message = LimpopoBounds.MESSAGE)
    @DecimalMax(value = LimpopoBounds.MAX_LONGITUDE, message = LimpopoBounds.MESSAGE)
    private Double longitude;
    
  @NotBlank(message = "Sighting date/time is required")
    private String sightingDateTime;

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLocationText() { return locationText; }
    public void setLocationText(String locationText) { this.locationText = locationText; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getSightingDateTime() { return sightingDateTime; }
    public void setSightingDateTime(String sightingDateTime) { this.sightingDateTime = sightingDateTime; }  
    
}
