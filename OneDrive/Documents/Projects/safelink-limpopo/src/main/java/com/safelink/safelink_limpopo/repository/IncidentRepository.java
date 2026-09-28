/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.safelink.safelink_limpopo.repository;

/**
 *
 * @author matha
 */
import com.safelink.safelink_limpopo.entity.Incident;
import com.safelink.safelink_limpopo.entity.IncidentStatus;
import com.safelink.safelink_limpopo.entity.IncidentType;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface IncidentRepository extends JpaRepository<Incident, Long> {

    // The incidents one user reported, newest first ("My reports")
    List<Incident> findByReportedByOrderByDateTimeReportedDesc(User reportedBy);

    // Moderator dashboard
    List<Incident> findByStatusOrderByDateTimeReportedAsc(IncidentStatus status);   // the queue, oldest first

    List<Incident> findByVerifiedAtIsNotNull();                                     // for "average time to verify"

    long countByIncidentTypeAndStatusIn(IncidentType incidentType, Collection<IncidentStatus> statuses);

    // For the statistics
    long countByIncidentType(IncidentType incidentType);

    long countByStatus(IncidentStatus status);

    long countByDateTimeReportedGreaterThanEqualAndDateTimeReportedLessThan(LocalDateTime from, LocalDateTime to);
}
