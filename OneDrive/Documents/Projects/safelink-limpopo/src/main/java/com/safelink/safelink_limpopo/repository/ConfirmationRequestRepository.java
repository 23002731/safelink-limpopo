package com.safelink.safelink_limpopo.repository;

import com.safelink.safelink_limpopo.entity.ConfirmationRequest;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ConfirmationRequestRepository extends JpaRepository<ConfirmationRequest, Long> {

    // All requests a moderator still has to look at, newest first
    List<ConfirmationRequest> findByHandledFalseOrderByRequestedAtDesc();

    // The open requests of one case
    List<ConfirmationRequest> findByCaseTypeAndCaseIdAndHandledFalse(String caseType, Long caseId);

    // Did this user already ask for this case? (so a double click does not create two requests)
    boolean existsByCaseTypeAndCaseIdAndRequestedByAndHandledFalse(String caseType, Long caseId, User requestedBy);

    void deleteByCaseTypeAndCaseId(String caseType, Long caseId);
}
