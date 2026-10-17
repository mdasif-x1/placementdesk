package com.placementdesk.placementdesk_backend.notification.repository;

import com.placementdesk.placementdesk_backend.notification.entity.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    @Query(
        "SELECT a FROM Announcement a " +
        "WHERE a.targetAudience = 'ALL' " +
        "   OR (a.targetAudience = 'BRANCH' AND :branch IS NOT NULL AND a.targetBranch = :branch) " +
        "   OR (a.targetAudience = 'BATCH' AND :batch IS NOT NULL AND a.targetBatch = :batch) " +
        "   OR (a.targetAudience = 'DRIVE' AND a.targetDrive.id IN ( " +
        "       SELECT da.drive.id FROM DriveApplication da WHERE da.student.id = :studentUserId AND da.status <> 'WITHDRAWN' " +
        "   )) " +
        "ORDER BY a.createdAt DESC"
    )
    Page<Announcement> findAnnouncementsForStudent(
        @Param("studentUserId") Long studentUserId,
        @Param("branch") String branch,
        @Param("batch") String batch,
        Pageable pageable
    );

    Page<Announcement> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
