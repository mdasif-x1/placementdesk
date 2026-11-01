package com.placementdesk.placementdesk_backend.offer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record OfferResponseRequest(
    @NotBlank(message = "action is required")
    @Pattern(regexp = "ACCEPT|REJECT|DEFER", message = "action must be ACCEPT, REJECT, or DEFER")
    String action,

    @NotNull(message = "offerVersion is required for optimistic concurrency check")
    Integer offerVersion,

    String notes
) {}
