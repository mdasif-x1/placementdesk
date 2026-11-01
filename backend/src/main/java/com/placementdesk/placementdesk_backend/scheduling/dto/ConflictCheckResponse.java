package com.placementdesk.placementdesk_backend.scheduling.dto;

import java.util.List;

public record ConflictCheckResponse(
    boolean hasConflict,
    String conflictType,
    String message,
    List<String> conflictDetails
) {
    public static ConflictCheckResponse ok() {
        return new ConflictCheckResponse(false, "NONE", "No scheduling conflict detected", List.of());
    }

    public static ConflictCheckResponse conflict(String conflictType, String message, List<String> details) {
        return new ConflictCheckResponse(true, conflictType, message, details != null ? details : List.of());
    }
}
