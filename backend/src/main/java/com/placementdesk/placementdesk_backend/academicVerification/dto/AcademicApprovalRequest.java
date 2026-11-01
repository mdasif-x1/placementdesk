package com.placementdesk.placementdesk_backend.academicVerification.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AcademicApprovalRequest(
    @NotNull
    @Positive
    Long expectedSubmissionVersion
) {
}
