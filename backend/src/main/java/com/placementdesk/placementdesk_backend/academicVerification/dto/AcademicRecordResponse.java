package com.placementdesk.placementdesk_backend.academicVerification.dto;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AcademicRecordResponse(
    Long id,
    BigDecimal tenthPercentage,
    BigDecimal twelfthPercentage,
    BigDecimal diplomaPercentage,
    BigDecimal cgpa,
    Integer backlogCount,
    Integer gapYears,
    AcademicVerificationStatus status,
    Long submissionVersion,
    LocalDateTime submittedAt,
    LocalDateTime reviewedAt,
    String rejectionReason
) {
}
