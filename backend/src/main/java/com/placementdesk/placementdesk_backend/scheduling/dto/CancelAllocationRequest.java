package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotBlank;

public record CancelAllocationRequest(
    @NotBlank(message = "Cancellation reason is mandatory")
    String reason
) {}
