package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePanelRequest(
    Long driveId,
    Long roundId,

    @NotBlank(message = "Panel name is required")
    @Size(max = 100, message = "Panel name must not exceed 100 characters")
    String name,

    String description,
    Boolean isActive
) {
}
