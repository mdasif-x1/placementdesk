package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.time.LocalDateTime;

public record AllocationHistoryResponse(
    Long id,
    Long allocationId,
    String actionType,
    int scheduleVersion,
    LocalDateTime previousStartTime,
    LocalDateTime previousEndTime,
    Long previousRoomId,
    String previousRoomName,
    Long previousMemberId,
    String previousMemberName,
    LocalDateTime newStartTime,
    LocalDateTime newEndTime,
    Long newRoomId,
    String newRoomName,
    Long newMemberId,
    String newMemberName,
    String reason,
    String actorEmail,
    LocalDateTime createdAt
) {}
