package com.placementdesk.placementdesk_backend.academicVerification.dto;

import java.math.BigDecimal;

public record AcademicCorrectionValuesResponse(
    BigDecimal tenthPercentage,
    BigDecimal twelfthPercentage,
    BigDecimal diplomaPercentage,
    BigDecimal cgpa,
    Integer backlogCount,
    Integer gapYears
) {
}
