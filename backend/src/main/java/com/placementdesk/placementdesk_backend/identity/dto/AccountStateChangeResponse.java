package com.placementdesk.placementdesk_backend.identity.dto;

public record AccountStateChangeResponse(
    Long studentId,
    String email,
    String accountState,
    String eventType,
    String reason,
    int revokedSessionCount
) {
}
