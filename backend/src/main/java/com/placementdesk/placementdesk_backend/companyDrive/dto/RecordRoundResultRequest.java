package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RecordRoundResultRequest(
    @NotNull(message = "Student ID is required")
    Long studentId,

    @NotBlank(message = "Qualification status is required")
    String status,

    String score,

    String remarks
) {
}
