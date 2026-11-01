package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;
import java.util.List;

public record PanelResponse(
    Long id,
    Long driveId,
    String driveTitle,
    Long roundId,
    String roundName,
    String name,
    String description,
    boolean isActive,
    int memberCount,
    List<PanelMemberResponse> members,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
