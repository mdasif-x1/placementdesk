package com.placementdesk.placementdesk_backend.academicVerification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record AcademicRejectionRequest(
    @NotNull
    @Positive
    Long expectedSubmissionVersion,

    @NotBlank
    @Size(max = 1000)
    String reason
) {
}
