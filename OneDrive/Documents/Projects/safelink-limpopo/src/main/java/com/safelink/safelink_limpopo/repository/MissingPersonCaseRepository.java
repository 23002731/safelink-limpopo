/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.safelink.safelink_limpopo.repository;

/**
 *
 * @author matha
 */

import com.safelink.safelink_limpopo.entity.MissingPersonCase;
import com.safelink.safelink_limpopo.entity.MissingPersonStatus;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface MissingPersonCaseRepository extends JpaRepository<MissingPersonCase, Long> {

    // The cases one user reported, newest first ("My reports")
    List<MissingPersonCase> findByReportedByOrderByDateReportedDesc(User reportedBy);

    // For the statistics
    long countByStatus(MissingPersonStatus status);

    long countByDateReportedGreaterThanEqualAndDateReportedLessThan(LocalDateTime from, LocalDateTime to);
}
