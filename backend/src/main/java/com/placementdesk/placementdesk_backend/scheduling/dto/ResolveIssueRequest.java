package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotBlank;

public record ResolveIssueRequest(
    @NotBlank(message = "Resolution action is required")
    String action,

    @NotBlank(message = "Resolution notes are mandatory for audited repair")
    String notes
) {}
