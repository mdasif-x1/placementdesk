package com.placementdesk.placementdesk_backend.academicVerification.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record VerifiedAcademicEligibilityResponse(
    Long academicRecordId,
    Long submissionVersion,
    BigDecimal tenthPercentage,
    BigDecimal twelfthPercentage,
    BigDecimal diplomaPercentage,
    BigDecimal cgpa,
    Integer backlogCount,
    Integer gapYears,
    LocalDateTime verifiedAt
) {
}
