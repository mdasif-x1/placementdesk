
package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record DriveLifecycleAuditResponse(
    Long id,
    String actorEmail,
    String eventType,
    String fromStatus,
    String toStatus,
    String reason,
    LocalDateTime previousDeadline,
    LocalDateTime newDeadline,
    LocalDateTime createdAt
) {
}
