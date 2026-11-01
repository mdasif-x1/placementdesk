package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.Size;

public record WithdrawApplicationRequest(
    @Size(max = 500, message = "Withdrawal reason must not exceed 500 characters")
    String reason
) {}
