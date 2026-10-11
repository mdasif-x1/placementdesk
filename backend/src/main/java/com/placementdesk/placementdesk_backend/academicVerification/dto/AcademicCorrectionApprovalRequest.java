package com.placementdesk.placementdesk_backend.academicVerification.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record AcademicCorrectionApprovalRequest(
    @NotNull
    @PositiveOrZero
    Long expectedLockVersion
) {
}
