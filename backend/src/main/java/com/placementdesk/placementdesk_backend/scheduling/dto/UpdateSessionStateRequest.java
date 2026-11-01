package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateSessionStateRequest(
    @NotBlank(message = "Action is mandatory (CHECK_IN, WAIT, START, COMPLETE, MARK_ABSENT, RE_CHECK_IN)")
    String action,
    String notes
) {}
