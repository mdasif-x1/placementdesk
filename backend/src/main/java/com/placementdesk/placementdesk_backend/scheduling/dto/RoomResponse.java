package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record RoomResponse(
    Long id,
    String name,
    String building,
    String locationDetail,
    Integer capacity,
    boolean isActive,
    String notes,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
