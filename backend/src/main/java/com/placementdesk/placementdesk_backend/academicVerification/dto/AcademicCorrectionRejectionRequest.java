package com.placementdesk.placementdesk_backend.academicVerification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record AcademicCorrectionRejectionRequest(
    @NotNull
    @PositiveOrZero
    Long expectedLockVersion,

    @NotBlank
    @Size(max = 1000)
    String decisionReason
) {
}
