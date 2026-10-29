package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record StudentScheduleResponse(
    Long allocationId,
    Long driveId,
    String driveTitle,
    String companyName,
    Long roundId,
    String roundName,
    Integer roundSequence,
    LocalDateTime startTime,
    LocalDateTime endTime,
    String roomName,
    String roomBuilding,
    String panelName,
    String interviewerName,
    String notes,
    String status
) {}
