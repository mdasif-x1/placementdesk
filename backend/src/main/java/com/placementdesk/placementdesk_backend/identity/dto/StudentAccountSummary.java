package com.placementdesk.placementdesk_backend.identity.dto;

import java.time.LocalDateTime;

public record StudentAccountSummary(
    Long id,
    String email,
    String fullName,
    String rollNumber,
    String branch,
    String batch,
    String accountState,
    LocalDateTime createdAt
) {
}
