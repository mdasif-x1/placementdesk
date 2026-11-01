
package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDeadlineExtensionRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleAuditResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveLifecycleAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveLifecycleAuditLogRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class DriveLifecycleService {

    private static final Set<String> LIFECYCLE_STATUSES = Set.of(
        "PUBLISHED",
        "CLOSED",
        "IN_PROGRESS",
        "COMPLETED",
        "CANCELLED"
    );

    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = Map.of(
        "DRAFT", Set.of("PUBLISHED"),
        "PUBLISHED", Set.of("CLOSED", "IN_PROGRESS", "CANCELLED", "COMPLETED"),
        "IN_PROGRESS", Set.of("CLOSED", "COMPLETED", "CANCELLED"),
        "CLOSED", Set.of("IN_PROGRESS", "COMPLETED"),
        "COMPLETED", Set.of(),
        "CANCELLED", Set.of()
    );

    private final DriveDraftRepository driveDraftRepository;
    private final DriveCriteriaSnapshotRepository criteriaSnapshotRepository;
    private final DriveLifecycleAuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public DriveLifecycleService(
        DriveDraftRepository driveDraftRepository,
        DriveCriteriaSnapshotRepository criteriaSnapshotRepository,
        DriveLifecycleAuditLogRepository auditLogRepository,
        UserRepository userRepository
    ) {
        this.driveDraftRepository = driveDraftRepository;
        this.criteriaSnapshotRepository = criteriaSnapshotRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public DriveLifecycleResponse publishDrive(Long driveId, String actorEmail) {
        DriveDraft drive = findDrive(driveId);
        User actor = findActor(actorEmail);

        validateTransition(drive.getStatus(), "PUBLISHED");
        validatePublishCriteria(drive);

        int nextVersion = criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(driveId)
            .map(snapshot -> snapshot.getCriteriaVersion() + 1)
            .orElse(1);

        DriveCriteriaSnapshot snapshot = new DriveCriteriaSnapshot(
            drive,
            nextVersion,
            drive.getEligibleBatch(),
            drive.getEligibleBranches(),
            drive.getMinimumCgpa(),
            drive.getMaximumBacklogs(),
            drive.getApplicationDeadline(),
            actor
        );

        criteriaSnapshotRepository.save(snapshot);

        String oldStatus = drive.getStatus();
        drive.setStatus("PUBLISHED");
        driveDraftRepository.save(drive);

        saveAudit(
            drive,
            actor,
            "PUBLISHED",
            oldStatus,
            "PUBLISHED",
            null,
            null,
            null
        );

        return toLifecycleResponse(drive);
    }

    @Transactional
    public DriveLifecycleResponse closeDrive(
        Long driveId,
        DriveLifecycleRequest request,
        String actorEmail
    ) {
        validateLifecycleRequest(request);

        return changeStatus(
            driveId,
            "CLOSED",
            request.reason(),
            actorEmail
        );
    }

    @Transactional
    public DriveLifecycleResponse cancelDrive(
        Long driveId,
        DriveLifecycleRequest request,
        String actorEmail
    ) {
        validateLifecycleRequest(request);

        return changeStatus(
            driveId,
            "CANCELLED",
            request.reason(),
            actorEmail
        );
    }

    @Transactional
    public DriveLifecycleResponse startDrive(Long driveId, String actorEmail) {
        return changeStatus(
            driveId,
            "IN_PROGRESS",
            null,
            actorEmail
        );
    }

    @Transactional
    public DriveLifecycleResponse completeDrive(Long driveId, String actorEmail) {
        return changeStatus(
            driveId,
            "COMPLETED",
            null,
            actorEmail
        );
    }

    @Transactional
    public DriveLifecycleResponse extendDeadline(
        Long driveId,
        DriveDeadlineExtensionRequest request,
        String actorEmail
    ) {
        if (request == null) {
            throw new IllegalArgumentException(
                "Deadline extension data is required."
            );
        }

        DriveDraft drive = findDrive(driveId);
        User actor = findActor(actorEmail);

        String status = drive.getStatus();

        if (!Set.of("PUBLISHED", "IN_PROGRESS").contains(status)) {
            throw new IllegalStateException(
                "Deadline can only be extended for published or in-progress drives."
            );
        }

        LocalDateTime oldDeadline = drive.getApplicationDeadline();
        LocalDateTime newDeadline = request.newDeadline();

        if (newDeadline == null) {
            throw new IllegalArgumentException(
                "A new application deadline is required."
            );
        }

        if (oldDeadline != null && !newDeadline.isAfter(oldDeadline)) {
            throw new IllegalArgumentException(
                "The new deadline must be later than the current deadline."
            );
        }

        DriveCriteriaSnapshot previousSnapshot = criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(driveId)
            .orElseThrow(() -> new IllegalStateException(
                "Published criteria snapshot not found."
            ));

        int nextVersion = previousSnapshot.getCriteriaVersion() + 1;

        DriveCriteriaSnapshot updatedSnapshot = new DriveCriteriaSnapshot(
            drive,
            nextVersion,
            previousSnapshot.getEligibleBatch(),
            previousSnapshot.getEligibleBranches(),
            previousSnapshot.getMinimumCgpa(),
            previousSnapshot.getMaximumBacklogs(),
            newDeadline,
            actor
        );

        criteriaSnapshotRepository.save(updatedSnapshot);

        drive.setApplicationDeadline(newDeadline);
        driveDraftRepository.save(drive);

        saveAudit(
            drive,
            actor,
            "DEADLINE_EXTENDED",
            status,
            status,
            request.reason(),
            oldDeadline,
            newDeadline
        );

        return toLifecycleResponse(drive);
    }

    @Transactional(readOnly = true)
    public List<DriveLifecycleAuditResponse> getDriveHistory(Long driveId) {
        findDrive(driveId);

        return auditLogRepository
            .findAllByDrive_IdOrderByCreatedAtDesc(driveId)
            .stream()
            .map(audit -> new DriveLifecycleAuditResponse(
                audit.getId(),
                audit.getActor().getEmail(),
                audit.getEventType(),
                audit.getFromStatus(),
                audit.getToStatus(),
                audit.getReason(),
                audit.getPreviousDeadline(),
                audit.getNewDeadline(),
                audit.getCreatedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public Page<DriveDraftResponse> listLifecycleDrives(
        String status,
        String search,
        Pageable pageable
    ) {
        if (pageable == null) {
            throw new IllegalArgumentException("Page request is required");
        }

        String normalizedStatus =
            status == null || status.isBlank()
                ? null
                : status.trim().toUpperCase(Locale.ROOT);

        if (normalizedStatus != null
            && !LIFECYCLE_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException(
                "Invalid lifecycle drive status"
            );
        }

        String normalizedSearch =
            search == null || search.isBlank()
                ? null
                : search.trim();

        return driveDraftRepository
            .findLifecycleDrives(
                normalizedStatus,
                normalizedSearch,
                pageable
            )
            .map(this::toDriveDraftResponse);
    }

    private DriveLifecycleResponse changeStatus(
        Long driveId,
        String targetStatus,
        String reason,
        String actorEmail
    ) {
        DriveDraft drive = findDrive(driveId);
        User actor = findActor(actorEmail);

        if (Set.of("CLOSED", "CANCELLED").contains(targetStatus)
            && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException(
                "A reason is required for this lifecycle action."
            );
        }

        String oldStatus = drive.getStatus();
        validateTransition(oldStatus, targetStatus);

        drive.setStatus(targetStatus);
        driveDraftRepository.save(drive);

        saveAudit(
            drive,
            actor,
            targetStatus,
            oldStatus,
            targetStatus,
            reason,
            null,
            null
        );

        return toLifecycleResponse(drive);
    }

    private void validateLifecycleRequest(DriveLifecycleRequest request) {
        if (request == null
            || request.reason() == null
            || request.reason().isBlank()) {
            throw new IllegalArgumentException(
                "A reason is required for this lifecycle action."
            );
        }
    }

    private void validateTransition(String current, String target) {
        if (current == null) {
            throw new IllegalStateException(
                "Current drive status is missing."
            );
        }

        Set<String> allowed = ALLOWED_TRANSITIONS.getOrDefault(
            current.toUpperCase(Locale.ROOT),
            Set.of()
        );

        if (!allowed.contains(target)) {
            throw new IllegalStateException(
                "Invalid drive lifecycle transition: "
                    + current + " -> " + target
            );
        }
    }

    private void validatePublishCriteria(DriveDraft drive) {
        if (drive.getTitle() == null || drive.getTitle().isBlank()) {
            throw new IllegalArgumentException(
                "Drive title is required before publishing."
            );
        }

        if (drive.getRole() == null || drive.getRole().isBlank()) {
            throw new IllegalArgumentException(
                "Drive role is required before publishing."
            );
        }

        if (drive.getEligibleBatch() == null
            || drive.getEligibleBatch().isBlank()) {
            throw new IllegalArgumentException(
                "Eligible batch is required before publishing."
            );
        }

        if (drive.getEligibleBranches() == null
            || drive.getEligibleBranches().isBlank()) {
            throw new IllegalArgumentException(
                "Eligible branches are required before publishing."
            );
        }

        if (drive.getApplicationDeadline() == null
            || !drive.getApplicationDeadline().isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                "A future application deadline is required before publishing."
            );
        }
    }

    private DriveDraft findDrive(Long driveId) {
        if (driveId == null) {
            throw new IllegalArgumentException("Drive ID is required.");
        }

        return driveDraftRepository.findById(driveId)
            .orElseThrow(() -> new IllegalArgumentException(
                "Drive not found: " + driveId
            ));
    }

    private User findActor(String actorEmail) {
        return userRepository.findByEmail(actorEmail)
            .orElseThrow(() -> new IllegalArgumentException(
                "Authenticated TPO account not found."
            ));
    }

    private DriveLifecycleResponse toLifecycleResponse(DriveDraft drive) {
        Integer criteriaVersion = criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(drive.getId())
            .map(DriveCriteriaSnapshot::getCriteriaVersion)
            .orElse(null);

        return new DriveLifecycleResponse(
            drive.getId(),
            drive.getTitle(),
            drive.getStatus(),
            criteriaVersion,
            drive.getApplicationDeadline()
        );
    }

    private DriveDraftResponse toDriveDraftResponse(DriveDraft drive) {
        String branches = drive.getEligibleBranches();

        List<String> eligibleBranches =
            branches == null || branches.isBlank()
                ? List.of()
                : List.of(branches.split("\\R"));

        return new DriveDraftResponse(
            drive.getId(),
            drive.getCompany().getId(),
            drive.getCompany().getName(),
            drive.getTitle(),
            drive.getRole(),
            drive.getLocation(),
            drive.getPackageLpa(),
            drive.getEligibleBatch(),
            eligibleBranches,
            drive.getMinimumCgpa(),
            drive.getMaximumBacklogs(),
            drive.getApplicationDeadline(),
            drive.getDescription(),
            drive.getAttachmentUrl(),
            drive.getStatus(),
            drive.getCreatedAt(),
            drive.getUpdatedAt()
        );
    }

    private void saveAudit(
        DriveDraft drive,
        User actor,
        String eventType,
        String fromStatus,
        String toStatus,
        String reason,
        LocalDateTime previousDeadline,
        LocalDateTime newDeadline
    ) {
        DriveLifecycleAuditLog audit = new DriveLifecycleAuditLog(
            drive,
            actor,
            eventType,
            fromStatus,
            toStatus,
            reason,
            previousDeadline,
            newDeadline
        );

        auditLogRepository.save(audit);
    }
}
