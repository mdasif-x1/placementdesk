package com.placementdesk.placementdesk_backend.scheduling.dto;

import com.placementdesk.placementdesk_backend.scheduling.entity.SchedulingReconciliationIssue;
import java.time.LocalDateTime;

public record ReconciliationIssueResponse(
    Long id,
    String issueType,
    Long driveId,
    Long roundId,
    Long sessionId,
    Long allocationId,
    Long studentId,
    String severity,
    String status,
    String details,
    String resolutionAction,
    String resolutionNotes,
    String resolvedBy,
    LocalDateTime resolvedAt,
    String correlationId,
    LocalDateTime detectedAt,
    LocalDateTime createdAt
) {
    public static ReconciliationIssueResponse fromEntity(SchedulingReconciliationIssue entity) {
        return new ReconciliationIssueResponse(
            entity.getId(),
            entity.getIssueType(),
            entity.getDriveId(),
            entity.getRoundId(),
            entity.getSessionId(),
            entity.getAllocationId(),
            entity.getStudentId(),
            entity.getSeverity(),
            entity.getStatus(),
            entity.getDetails(),
            entity.getResolutionAction(),
            entity.getResolutionNotes(),
            entity.getResolvedBy(),
            entity.getResolvedAt(),
            entity.getCorrelationId(),
            entity.getDetectedAt(),
            entity.getCreatedAt()
        );
    }
}
