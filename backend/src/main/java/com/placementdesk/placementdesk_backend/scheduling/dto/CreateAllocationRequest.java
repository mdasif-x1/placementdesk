package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record CreateAllocationRequest(
    @NotNull(message = "Drive ID is required")
    Long driveId,

    @NotNull(message = "Round ID is required")
    Long roundId,

    @NotNull(message = "Student ID is required")
    Long studentId,

    @NotNull(message = "Panel ID is required")
    Long panelId,

    Long panelMemberId,

    @NotNull(message = "Room ID is required")
    Long roomId,

    @NotNull(message = "Start time is required")
    LocalDateTime startTime,

    @NotNull(message = "End time is required")
    LocalDateTime endTime,

    @Size(max = 255, message = "Notes cannot exceed 255 characters")
    String notes
) {}
