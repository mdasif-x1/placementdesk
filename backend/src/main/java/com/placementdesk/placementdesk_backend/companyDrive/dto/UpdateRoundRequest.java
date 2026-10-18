package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateRoundRequest(
    @NotBlank(message = "Round name is required")
    @Size(max = 100, message = "Round name cannot exceed 100 characters")
    String name,

    @NotBlank(message = "Round type is required")
    String roundType,

    String description
) {
}
