
package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveLifecycleAuditLog;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DriveLifecycleAuditLogRepository
    extends JpaRepository<DriveLifecycleAuditLog, Long> {

    List<DriveLifecycleAuditLog> findAllByDrive_IdOrderByCreatedAtDesc(
        Long driveId
    );
}
