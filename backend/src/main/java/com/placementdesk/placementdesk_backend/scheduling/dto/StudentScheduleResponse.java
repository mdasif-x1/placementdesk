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
    String status,
    boolean isAcknowledged,
    LocalDateTime acknowledgedAt,
    int scheduleVersion,
    boolean isChanged,
    LocalDateTime rescheduledAt,
    String cancellationReason,
    String previousSlotSummary
) {
    // Backward-compatible constructor for Day 19 tests/code
    public StudentScheduleResponse(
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
    ) {
        this(
            allocationId, driveId, driveTitle, companyName,
            roundId, roundName, roundSequence,
            startTime, endTime, roomName, roomBuilding,
            panelName, interviewerName, notes, status,
            false, null, 1, false, null, null, null
        );
    }
}
