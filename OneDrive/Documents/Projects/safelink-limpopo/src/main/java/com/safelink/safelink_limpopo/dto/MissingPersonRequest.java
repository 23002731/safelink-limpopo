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

public class MissingPersonRequest {

    @NotBlank(message = "Full name is required")
    @Size(max = 255, message = "Full name is too long")
    private String fullName;

    @Min(value = 0, message = "Age cannot be negative")
    @Max(value = 130, message = "Age must be realistic")
    private Integer age;

    @Size(max = 2000, message = "Description must be under 2000 characters")
    private String description;

    @DecimalMin(value = "-90.0", message = "Latitude must be between -90 and 90")
    @DecimalMax(value = "90.0", message = "Latitude must be between -90 and 90")
    private Double lastSeenLatitude;

    @DecimalMin(value = "-180.0", message = "Longitude must be between -180 and 180")
    @DecimalMax(value = "180.0", message = "Longitude must be between -180 and 180")
    private Double lastSeenLongitude;

    @NotBlank(message = "Last seen date/time is required")
    private String lastSeenDateTime;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Double getLastSeenLatitude() { return lastSeenLatitude; }
    public void setLastSeenLatitude(Double lastSeenLatitude) { this.lastSeenLatitude = lastSeenLatitude; }

    public Double getLastSeenLongitude() { return lastSeenLongitude; }
    public void setLastSeenLongitude(Double lastSeenLongitude) { this.lastSeenLongitude = lastSeenLongitude; }

    public String getLastSeenDateTime() { return lastSeenDateTime; }
    public void setLastSeenDateTime(String lastSeenDateTime) { this.lastSeenDateTime = lastSeenDateTime; }
}