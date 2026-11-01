package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ResolveReviewItemRequest(
    @NotNull(message = "Resolution action is required")
    @NotBlank(message = "Resolution action cannot be blank")
    String resolution,

    @NotNull(message = "Resolution notes are mandatory")
    @NotBlank(message = "Resolution notes cannot be blank")
    @Size(min = 3, max = 500, message = "Notes must be between 3 and 500 characters")
    String notes
) {}
