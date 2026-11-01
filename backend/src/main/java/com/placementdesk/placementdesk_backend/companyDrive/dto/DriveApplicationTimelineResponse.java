package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;
import java.util.List;

public record DriveApplicationTimelineResponse(
    Long applicationId,
    Long driveId,
    String companyName,
    String driveTitle,
    String role,
    String location,
    String currentStatus,
    LocalDateTime appliedAt,
    LocalDateTime withdrawnAt,
    String withdrawalReason,
    Integer criteriaVersion,
    Long academicVersion,
    Long resumeVersionId,
    List<StudentRoundTimelineItem> rounds,
    List<TimelineEvent> events
) {
    public DriveApplicationTimelineResponse(
        Long applicationId,
        Long driveId,
        String companyName,
        String driveTitle,
        String currentStatus,
        LocalDateTime appliedAt,
        LocalDateTime withdrawnAt,
        String withdrawalReason,
        Integer criteriaVersion,
        Long academicVersion,
        Long resumeVersionId,
        List<TimelineEvent> events
    ) {
        this(
            applicationId,
            driveId,
            companyName,
            driveTitle,
            null,
            null,
            currentStatus,
            appliedAt,
            withdrawnAt,
            withdrawalReason,
            criteriaVersion,
            academicVersion,
            resumeVersionId,
            List.of(),
            events
        );
    }

    public record TimelineEvent(
        Long auditId,
        String eventType,
        String fromStatus,
        String toStatus,
        String actorRole,
        String actorEmail,
        String reason,
        LocalDateTime timestamp
    ) {}
}
