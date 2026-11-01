package com.placementdesk.placementdesk_backend.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateAnnouncementRequest(
    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title cannot exceed 200 characters")
    String title,

    @NotBlank(message = "Message is required")
    String message,

    @NotBlank(message = "Target audience is required")
    String targetAudience, // ALL, BRANCH, BATCH, DRIVE

    String targetBranch,

    String targetBatch,

    Long targetDriveId,

    Boolean sendCompanionEmail
) {
    public CreateAnnouncementRequest {
        if (sendCompanionEmail == null) {
            sendCompanionEmail = false;
        }
    }
}
