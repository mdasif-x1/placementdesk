package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record PanelMemberResponse(
    Long id,
    Long panelId,
    String panelName,
    Long userId,
    String name,
    String email,
    String phone,
    String roleTitle,
    boolean isActive,
    int availabilitySlotCount,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
