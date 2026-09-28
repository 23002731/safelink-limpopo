package com.safelink.safelink_limpopo.repository;

import com.safelink.safelink_limpopo.entity.StatusUpdate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StatusUpdateRepository extends JpaRepository<StatusUpdate, Long> {

    // The timeline of one case, oldest first
    List<StatusUpdate> findByCaseTypeAndCaseIdOrderByChangedAtAscIdAsc(String caseType, Long caseId);

    void deleteByCaseTypeAndCaseId(String caseType, Long caseId);
}
