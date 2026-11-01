package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record PublishScheduleResponse(
    Long roundId,
    int scheduleVersion,
    int publishedCount,
    LocalDateTime publishedAt,
    String notes
) {
    public int publishedAllocationsCount() {
        return publishedCount;
    }
}
