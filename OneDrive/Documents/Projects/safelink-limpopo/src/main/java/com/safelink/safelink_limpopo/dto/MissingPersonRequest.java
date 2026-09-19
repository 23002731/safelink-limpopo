/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;

/**
 *
 * @author matha
 */
public class MissingPersonRequest {
     private String fullName;
    private Integer age;
    private String description;
    private Double lastSeenLatitude;
    private Double lastSeenLongitude;
    private String lastSeenDateTime; // ISO format, e.g. "2026-09-18T10:00:00"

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
