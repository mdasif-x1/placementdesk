package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CorrectRoundResultRequest(
    @NotNull(message = "New status is required")
    @NotBlank(message = "New status cannot be blank")
    String newStatus,

    String newScore,

    @NotNull(message = "Correction reason is mandatory")
    @NotBlank(message = "Correction reason cannot be blank")
    @Size(min = 5, max = 500, message = "Reason must be between 5 and 500 characters")
    String reason,

    Integer expectedVersion
) {}
