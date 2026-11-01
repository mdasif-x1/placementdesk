package com.placementdesk.placementdesk_backend.notification.dto;

import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;

import java.time.Instant;

public record NotificationResponse(
    Long id,
    String title,
    String message,
    String notificationType,
    String status,
    Instant readAt,
    Instant acknowledgedAt,
    Instant createdAt
) {
    public static NotificationResponse fromEntity(InAppNotification n) {
        return new NotificationResponse(
            n.getId(),
            n.getTitle(),
            n.getMessage(),
            n.getNotificationType(),
            n.getStatus(),
            n.getReadAt(),
            n.getAcknowledgedAt(),
            n.getCreatedAt()
        );
    }
}
