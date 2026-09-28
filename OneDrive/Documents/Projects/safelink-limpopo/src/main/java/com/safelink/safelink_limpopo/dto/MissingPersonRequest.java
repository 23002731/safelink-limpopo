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

public class MissingPersonRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 255, message = "Full name is too long")
    private String fullName;

    @Min(value = 0, message = "Age cannot be negative")
    @Max(value = 130, message = "Age must be realistic")
    private Integer age;

    @Size(max = 2000, message = "Description must be under 2000 characters")
    private String description;

    // The place in words. It is required for a new report; the map pin (latitude/longitude) stays optional.
    @NotBlank(message = "Village, area or landmark is required")
    @Size(max = 200, message = "Village, area or landmark must be 200 characters or fewer")
    private String lastSeenPlace;

    @DecimalMin(value = LimpopoBounds.MIN_LATITUDE, message = LimpopoBounds.MESSAGE)
    @DecimalMax(value = LimpopoBounds.MAX_LATITUDE, message = LimpopoBounds.MESSAGE)
    private Double lastSeenLatitude;

    @DecimalMin(value = LimpopoBounds.MIN_LONGITUDE, message = LimpopoBounds.MESSAGE)
    @DecimalMax(value = LimpopoBounds.MAX_LONGITUDE, message = LimpopoBounds.MESSAGE)
    private Double lastSeenLongitude;

    @NotBlank(message = "Last seen date/time is required")
    private String lastSeenDateTime;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getLastSeenPlace() { return lastSeenPlace; }
    public void setLastSeenPlace(String lastSeenPlace) { this.lastSeenPlace = lastSeenPlace; }

    public Double getLastSeenLatitude() { return lastSeenLatitude; }
    public void setLastSeenLatitude(Double lastSeenLatitude) { this.lastSeenLatitude = lastSeenLatitude; }

    public Double getLastSeenLongitude() { return lastSeenLongitude; }
    public void setLastSeenLongitude(Double lastSeenLongitude) { this.lastSeenLongitude = lastSeenLongitude; }

    public String getLastSeenDateTime() { return lastSeenDateTime; }
    public void setLastSeenDateTime(String lastSeenDateTime) { this.lastSeenDateTime = lastSeenDateTime; }
}