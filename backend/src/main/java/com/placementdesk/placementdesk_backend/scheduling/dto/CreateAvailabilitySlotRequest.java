package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateAvailabilitySlotRequest(
    @NotNull(message = "Start time is required")
    LocalDateTime startTime,

    @NotNull(message = "End time is required")
    LocalDateTime endTime,

    @Size(max = 255, message = "Notes must not exceed 255 characters")
    String notes
) {
}
