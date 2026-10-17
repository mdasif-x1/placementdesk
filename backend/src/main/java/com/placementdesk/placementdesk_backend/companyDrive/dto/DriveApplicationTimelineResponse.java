package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;
import java.util.List;

public record DriveApplicationTimelineResponse(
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
