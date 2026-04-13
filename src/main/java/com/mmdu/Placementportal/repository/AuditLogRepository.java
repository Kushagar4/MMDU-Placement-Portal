package com.mmdu.Placementportal.repository;

import com.mmdu.Placementportal.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AuditLogRepository
        extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findAllByOrderByCreatedAtDesc();
    List<AuditLog> findByPerformedByOrderByCreatedAtDesc(String username);
}