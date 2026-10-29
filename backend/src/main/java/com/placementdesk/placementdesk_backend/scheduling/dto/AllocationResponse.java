package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record AllocationResponse(
    Long id,
    Long driveId,
    String driveTitle,
    Long roundId,
    String roundName,
    Integer roundSequence,
    Long applicationId,
    Long studentId,
    String studentName,
    String studentEmail,
    String studentRollNumber,
    Long panelId,
    String panelName,
    Long panelMemberId,
    String interviewerName,
    String interviewerEmail,
    Long roomId,
    String roomName,
    String roomBuilding,
    Integer roomCapacity,
    LocalDateTime startTime,
    LocalDateTime endTime,
    String status,
    boolean isPublished,
    int scheduleVersion,
    String generatedBy,
    String proposalStatus,
    String notes,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
