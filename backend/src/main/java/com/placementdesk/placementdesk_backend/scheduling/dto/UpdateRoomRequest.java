package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateRoomRequest(
    @NotBlank(message = "Room name is required")
    @Size(max = 100, message = "Room name must not exceed 100 characters")
    String name,

    @Size(max = 100, message = "Building name must not exceed 100 characters")
    String building,

    @Size(max = 255, message = "Location detail must not exceed 255 characters")
    String locationDetail,

    @NotNull(message = "Capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    Integer capacity,

    Boolean isActive,

    String notes
) {
}
