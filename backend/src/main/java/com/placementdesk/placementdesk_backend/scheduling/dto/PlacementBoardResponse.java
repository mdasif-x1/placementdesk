package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.util.List;

public record PlacementBoardResponse(
    Long roundId,
    long totalCount,
    long scheduledCount,
    long checkedInCount,
    long waitingCount,
    long inProgressCount,
    long completedCount,
    long absentCount,
    List<InterviewSessionResponse> sessions
) {}
