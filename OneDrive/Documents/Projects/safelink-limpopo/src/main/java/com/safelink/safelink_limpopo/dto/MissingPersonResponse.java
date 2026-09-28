/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.safelink.safelink_limpopo.dto;

/**
 *
 * @author matha
 */
import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import java.time.LocalDateTime;


public class MissingPersonResponse {
    
     private Long id;
    private String fullName;
    private Integer age;
    private String description;
    private String lastSeenPlace;
    private Double lastSeenLatitude;
    private Double lastSeenLongitude;
    private LocalDateTime lastSeenDateTime;
    private MissingPersonStatus status;
    private LocalDateTime dateReported;

    public MissingPersonResponse(MissingPersonCase c) {
        this.id = c.getId();
        this.fullName = c.getFullName();
        this.age = c.getAge();
        this.description = c.getDescription();
        this.lastSeenPlace = c.getLastSeenPlace();
        this.lastSeenDateTime = c.getLastSeenDateTime();
        // FOUND_DECEASED is never shown publicly: it is sent as CLOSED (the page says "Case closed")
        this.status = c.getStatus() == MissingPersonStatus.FOUND_DECEASED ? MissingPersonStatus.CLOSED : c.getStatus();
        this.dateReported = c.getDateReported();
        if (c.getLastSeenLocation() != null) {
            this.lastSeenLatitude = c.getLastSeenLocation().getY();
            this.lastSeenLongitude = c.getLastSeenLocation().getX();
        }
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public Integer getAge() { return age; }
    public String getDescription() { return description; }
    public String getLastSeenPlace() { return lastSeenPlace; }
    public Double getLastSeenLatitude() { return lastSeenLatitude; }
    public Double getLastSeenLongitude() { return lastSeenLongitude; }
    public LocalDateTime getLastSeenDateTime() { return lastSeenDateTime; }
    public MissingPersonStatus getStatus() { return status; }
    public LocalDateTime getDateReported() { return dateReported; }
    
}
