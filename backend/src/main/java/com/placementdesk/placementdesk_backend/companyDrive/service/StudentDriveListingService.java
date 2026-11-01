package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentDriveResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentDriveListingService {

    private final DriveDraftRepository driveDraftRepository;
    private final DriveCriteriaSnapshotRepository snapshotRepository;

    public StudentDriveListingService(
        DriveDraftRepository driveDraftRepository,
        DriveCriteriaSnapshotRepository snapshotRepository
    ) {
        this.driveDraftRepository = driveDraftRepository;
        this.snapshotRepository = snapshotRepository;
    }


    @Transactional(readOnly = true)
    public Page<StudentDriveResponse> findAvailableDrives(
        String search,
        String branch,
        String batch,
        String status,
        int page,
        int size
    ) {
        if (page < 0) {
            throw new IllegalArgumentException(
                "Page number cannot be negative"
            );
        }

        if (size < 1 || size > 50) {
            throw new IllegalArgumentException(
                "Page size must be between 1 and 50"
            );
        }

        String normalizedSearch = normalizeFilter(search);
        String normalizedBranch = normalizeFilter(branch);
        String normalizedBatch = normalizeFilter(batch);
        String normalizedStatus = normalizeFilter(status);

        if (normalizedStatus != null) {
            normalizedStatus = normalizedStatus.toUpperCase();

            if (!java.util.Set.of(
                "PUBLISHED",
                "IN_PROGRESS",
                "CLOSED",
                "COMPLETED",
                "CANCELLED"
            ).contains(normalizedStatus)) {
                throw new IllegalArgumentException(
                    "Unsupported drive status"
                );
            }
        }

        Pageable pageable = PageRequest.of(page, size);

        return driveDraftRepository.findStudentVisibleDrives(
                normalizedStatus,
                normalizedSearch,
                normalizedBranch,
                normalizedBatch,
                pageable
            )
            .map(this::toResponse);
    }

    private String normalizeFilter(String value) {
        return value == null || value.isBlank()
            ? null
            : value.trim();
    }

    private StudentDriveResponse toResponse(DriveDraft drive) {
        DriveCriteriaSnapshot snapshot = snapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(drive.getId())
            .orElse(null);

        return new StudentDriveResponse(
            drive.getId(),
            drive.getCompany().getName(),
            drive.getTitle(),
            drive.getRole(),
            drive.getLocation(),
            drive.getPackageLpa(),
            drive.getStatus(),
            snapshot == null ? null : snapshot.getEligibleBatch(),
            snapshot == null ? null : snapshot.getEligibleBranches(),
            snapshot == null ? null : snapshot.getMinimumCgpa(),
            snapshot == null ? null : snapshot.getMaximumBacklogs(),
            snapshot == null
                ? null
                : snapshot.getApplicationDeadline(),
            snapshot == null ? null : snapshot.getCriteriaVersion()
        );
    }
}
