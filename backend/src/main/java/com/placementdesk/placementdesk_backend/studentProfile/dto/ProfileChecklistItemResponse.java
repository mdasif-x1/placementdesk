package com.placementdesk.placementdesk_backend.studentProfile.dto;

public record ProfileChecklistItemResponse(
    String key,
    String label,
    boolean complete,
    boolean required
) {
}
