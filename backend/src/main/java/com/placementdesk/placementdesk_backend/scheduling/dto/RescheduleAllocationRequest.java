package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public record RescheduleAllocationRequest(
    @NotNull(message = "New start time is mandatory")
    LocalDateTime newStartTime,

    @NotNull(message = "New end time is mandatory")
    LocalDateTime newEndTime,

    Long newRoomId,

    Long newPanelMemberId,

    @NotBlank(message = "Reschedule reason is mandatory")
    String reason,

    String notes
) {
    public RescheduleAllocationRequest(
        LocalDateTime newStartTime,
        LocalDateTime newEndTime,
        Long newRoomId,
        Long newPanelMemberId,
        String reason
    ) {
        this(newStartTime, newEndTime, newRoomId, newPanelMemberId, reason, null);
    }
}
