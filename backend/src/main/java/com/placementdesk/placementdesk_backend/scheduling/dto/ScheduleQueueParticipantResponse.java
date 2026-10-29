package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record ScheduleQueueParticipantResponse(
    Long studentId,
    String fullName,
    String rollNumber,
    String branch,
    String email,
    Double cgpa,
    boolean isAllocated,
    Long allocationId,
    String allocationStatus,
    String proposalStatus,
    LocalDateTime startTime,
    LocalDateTime endTime,
    Long roomId,
    String roomName,
    Long panelId,
    String panelName,
    Long panelMemberId,
    String panelMemberName,
    String generatedBy
) {}
