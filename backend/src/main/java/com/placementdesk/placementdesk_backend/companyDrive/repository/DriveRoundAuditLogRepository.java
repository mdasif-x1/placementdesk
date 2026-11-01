package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DriveRoundAuditLogRepository extends JpaRepository<DriveRoundAuditLog, Long> {

    List<DriveRoundAuditLog> findByRound_IdOrderByCreatedAtDesc(Long roundId);
}
