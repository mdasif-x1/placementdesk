package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

public record GenerateProposalRequest(
    @NotNull(message = "Drive ID is required")
    Long driveId,

    @NotNull(message = "Round ID is required")
    Long roundId,

    Integer slotDurationMinutes,

    Integer breakMinutes,

    LocalDateTime windowStart,

    LocalDateTime windowEnd,

    List<Long> preferredPanelIds,

    List<Long> preferredRoomIds
) {}
