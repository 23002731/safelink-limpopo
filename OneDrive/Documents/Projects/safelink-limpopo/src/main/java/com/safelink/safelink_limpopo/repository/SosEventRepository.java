package com.safelink.safelink_limpopo.repository;

import com.safelink.safelink_limpopo.entity.SosEvent;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SosEventRepository extends JpaRepository<SosEvent, Long> {

    List<SosEvent> findByUserOrderByCreatedAtDesc(User user);

    // For the "few SOS per hour" limit
    long countByUserAndCreatedAtAfter(User user, LocalDateTime since);
}
