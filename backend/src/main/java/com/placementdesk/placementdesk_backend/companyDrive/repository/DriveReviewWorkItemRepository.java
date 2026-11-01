package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveReviewWorkItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriveReviewWorkItemRepository extends JpaRepository<DriveReviewWorkItem, Long> {

    List<DriveReviewWorkItem> findByDrive_IdAndStatus(Long driveId, String status);

    List<DriveReviewWorkItem> findByDrive_IdOrderByCreatedAtDesc(Long driveId);

    List<DriveReviewWorkItem> findByStatusOrderByCreatedAtDesc(String status);

    boolean existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
        Long driveId,
        Long studentId,
        String issueType,
        String status
    );

    Optional<DriveReviewWorkItem> findByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
        Long driveId,
        Long studentId,
        String issueType,
        String status
    );

    long countByDrive_IdAndStatus(Long driveId, String status);

    long countByStatus(String status);
}
