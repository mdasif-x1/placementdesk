package com.placementdesk.placementdesk_backend.academicVerification.dto;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AcademicCorrectionResponse(
    Long id,
    Long baseSubmissionVersion,
    BigDecimal proposedTenthPercentage,
    BigDecimal proposedTwelfthPercentage,
    BigDecimal proposedDiplomaPercentage,
    BigDecimal proposedCgpa,
    Integer proposedBacklogCount,
    Integer proposedGapYears,
    String correctionReason,
    AcademicCorrectionStatus status,
    LocalDateTime createdAt,
    LocalDateTime reviewedAt,
    String decisionReason
) {
}
