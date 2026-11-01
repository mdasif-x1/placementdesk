package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record InterviewSessionResponse(
    Long id,
    Long allocationId,
    Long driveId,
    String driveTitle,
    Long roundId,
    Integer roundSequence,
    String roundName,
    Long studentId,
    String studentName,
    String studentEmail,
    String studentRollNumber,
    String studentBranch,
    Long panelId,
    String panelName,
    Long panelMemberId,
    String panelMemberName,
    Long roomId,
    String roomName,
    String roomBuilding,
    LocalDateTime startTime,
    LocalDateTime endTime,
    String state,
    LocalDateTime checkedInAt,
    LocalDateTime waitingAt,
    LocalDateTime startedAt,
    LocalDateTime completedAt,
    LocalDateTime absentAt,
    String notes,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
