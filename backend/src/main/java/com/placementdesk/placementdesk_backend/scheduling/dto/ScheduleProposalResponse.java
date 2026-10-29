package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.util.List;

public record ScheduleProposalResponse(
    Long driveId,
    Long roundId,
    int totalCandidatesCount,
    int proposedCount,
    int unallocatedCount,
    List<AllocationResponse> proposedAllocations,
    List<UnallocatedStudentInfo> unallocatedStudents
) {}
