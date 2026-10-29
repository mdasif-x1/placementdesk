package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record ScheduleAcknowledgementResponse(
    Long allocationId,
    Long studentId,
    int scheduleVersion,
    boolean isAcknowledged,
    LocalDateTime acknowledgedAt
) {}
