package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DriveApplicationAuditLogRepository
    extends JpaRepository<DriveApplicationAuditLog, Long> {

    @EntityGraph(attributePaths = {"actor", "application"})
    List<DriveApplicationAuditLog> findByApplication_IdOrderByCreatedAtAsc(Long applicationId);
}
