package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record ReconciliationSummaryResponse(
    long openCount,
    long resolvedCount,
    int newlyDetectedCount,
    LocalDateTime lastRunAt
) {}
