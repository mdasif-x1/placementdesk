package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record AvailabilitySlotResponse(
    Long id,
    Long panelMemberId,
    String panelMemberName,
    Long panelId,
    String panelName,
    LocalDateTime startTime,
    LocalDateTime endTime,
    boolean isActive,
    String notes,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
