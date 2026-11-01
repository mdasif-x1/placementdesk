package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record StudentApplicationSummaryResponse(
    Long applicationId,
    Long driveId,
    String companyName,
    String driveTitle,
    String role,
    String location,
    String driveStatus,
    LocalDateTime applicationDeadline,
    String applicationStatus,
    LocalDateTime appliedAt,
    LocalDateTime withdrawnAt,
    String withdrawalReason,
    Integer criteriaVersion,
    Long academicVersion,
    Long resumeVersionId,
    boolean canWithdraw
) {}
