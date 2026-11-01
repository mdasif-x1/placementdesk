package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateRoundRequest(
    @NotNull(message = "Round sequence is required")
    @Min(value = 1, message = "Round sequence must be at least 1")
    Integer roundSequence,

    @NotBlank(message = "Round name is required")
    @Size(max = 100, message = "Round name cannot exceed 100 characters")
    String name,

    @NotBlank(message = "Round type is required")
    String roundType,

    String description
) {
}
