package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ApplicantReviewResponse(
    Long applicationId,
    Long driveId,
    String companyName,
    String driveTitle,
    Long studentId,
    String studentName,
    String rollNumber,
    String email,
    String branch,
    String batch,
    BigDecimal cgpa,
    Integer backlogCount,
    String applicationStatus,
    LocalDateTime appliedAt,
    LocalDateTime withdrawnAt,
    String withdrawalReason,
    Integer criteriaVersion,
    Long academicVersion,
    Long resumeVersionId
) {}
