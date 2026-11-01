package com.placementdesk.placementdesk_backend.academicVerification.dto;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AcademicReviewQueueItemResponse(
    Long recordId,
    String studentName,
    String rollNumber,
    String studentEmail,
    String branch,
    String batch,
    BigDecimal tenthPercentage,
    BigDecimal twelfthPercentage,
    BigDecimal diplomaPercentage,
    BigDecimal cgpa,
    Integer backlogCount,
    Integer gapYears,
    AcademicVerificationStatus status,
    Long submissionVersion,
    LocalDateTime submittedAt
) {
}
