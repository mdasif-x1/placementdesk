package com.placementdesk.placementdesk_backend.studentProfile.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProjectSaveRequest(

    @Size(max = 150)
    String projectName,

    @Size(max = 1000)
    String description,

    @Size(max = 500)
    String technologies,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String repositoryUrl,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String liveUrl
) {
    public ProjectSaveRequest {
        projectName = trim(projectName);
        description = trim(description);
        technologies = trim(technologies);
        repositoryUrl = trim(repositoryUrl);
        liveUrl = trim(liveUrl);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
