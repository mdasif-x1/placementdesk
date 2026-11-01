package com.placementdesk.placementdesk_backend.notification.dto;

import com.placementdesk.placementdesk_backend.notification.entity.Announcement;

import java.time.Instant;

public record AnnouncementResponse(
    Long id,
    String title,
    String message,
    String targetAudience,
    String targetBranch,
    String targetBatch,
    Long targetDriveId,
    String createdByName,
    Instant createdAt
) {
    public static AnnouncementResponse fromEntity(Announcement announcement) {
        return new AnnouncementResponse(
            announcement.getId(),
            announcement.getTitle(),
            announcement.getMessage(),
            announcement.getTargetAudience(),
            announcement.getTargetBranch(),
            announcement.getTargetBatch(),
            announcement.getTargetDrive() != null ? announcement.getTargetDrive().getId() : null,
            announcement.getCreatedBy() != null ? announcement.getCreatedBy().getEmail() : "TPO",
            announcement.getCreatedAt()
        );
    }
}
