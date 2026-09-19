/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.safelink.safelink_limpopo.repository;

/**
 *
 * @author matha
 */

import com.safelink.safelink_limpopo.entity.Sighting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SightingRepository extends JpaRepository<Sighting, Long> {
    List<Sighting> findByMissingPersonCaseId(Long caseId); 
    
}
