package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record PublishedScheduleVersionResponse(
    Long id,
    Long roundId,
    int scheduleVersion,
    int totalAllocations,
    String publishedByEmail,
    LocalDateTime publishedAt,
    String notes
) {}
