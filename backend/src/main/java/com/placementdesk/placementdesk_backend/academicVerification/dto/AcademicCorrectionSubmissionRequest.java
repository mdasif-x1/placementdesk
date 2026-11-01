package com.placementdesk.placementdesk_backend.academicVerification.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AcademicCorrectionSubmissionRequest(

    @NotNull
    @DecimalMin("0.00")
    @DecimalMax("100.00")
    @Digits(integer = 3, fraction = 2)
    BigDecimal proposedTenthPercentage,

    @NotNull
    @DecimalMin("0.00")
    @DecimalMax("100.00")
    @Digits(integer = 3, fraction = 2)
    BigDecimal proposedTwelfthPercentage,

    @DecimalMin("0.00")
    @DecimalMax("100.00")
    @Digits(integer = 3, fraction = 2)
    BigDecimal proposedDiplomaPercentage,

    @NotNull
    @DecimalMin("0.00")
    @DecimalMax("10.00")
    @Digits(integer = 2, fraction = 2)
    BigDecimal proposedCgpa,

    @NotNull
    @Min(0)
    Integer proposedBacklogCount,

    @NotNull
    @Min(0)
    Integer proposedGapYears,

    @NotBlank
    @Size(max = 1000)
    String correctionReason
) {
}
