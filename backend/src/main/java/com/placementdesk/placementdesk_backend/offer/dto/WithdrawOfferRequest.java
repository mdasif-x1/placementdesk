package com.placementdesk.placementdesk_backend.offer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO for withdrawing a placement offer (T47).
 */
public record WithdrawOfferRequest(
    @NotBlank(message = "withdrawalReason is required and cannot be blank")
    @Size(max = 1000, message = "withdrawalReason cannot exceed 1000 characters")
    String withdrawalReason,

    Boolean confirmAcceptedWithdrawal
) {}

