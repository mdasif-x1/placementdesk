package com.placementdesk.placementdesk_backend.studentResume.dto;

import java.time.LocalDateTime;

public record StudentResumeResponse(
    Long id,
    Integer versionNumber,
    String originalFileName,
    String contentType,
    String checksumSha256,
    Long sizeBytes,
    LocalDateTime uploadedAt,
    boolean active
) {
}
