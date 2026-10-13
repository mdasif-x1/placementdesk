package com.placementdesk.placementdesk_backend.studentProfile.dto;

public record ProjectResponse(
    Long id,
    String projectName,
    String description,
    String technologies,
    String repositoryUrl,
    String liveUrl,
    Integer displayOrder
) {
}
