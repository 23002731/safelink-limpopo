package com.safelink.safelink_limpopo.repository;

import com.safelink.safelink_limpopo.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    // The latest 100 entries, newest first (the id breaks a tie when two rows have the same time)
    List<AuditLog> findTop100ByOrderByCreatedAtDescIdDesc();

    // The same, but only one kind of action
    List<AuditLog> findTop100ByActionOrderByCreatedAtDescIdDesc(String action);
}
