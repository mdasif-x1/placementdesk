package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record UpdateAllocationRequest(
    Long panelId,
    Long panelMemberId,
    Long roomId,
    LocalDateTime startTime,
    LocalDateTime endTime,
    String status,
    @Size(max = 255, message = "Notes cannot exceed 255 characters")
    String notes
) {}
