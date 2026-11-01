package com.placementdesk.placementdesk_backend.studentProfile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CertificationSaveRequest(

    @NotBlank
    @Size(max = 200)
    String certificationName,

    @NotBlank
    @Size(max = 200)
    String issuingOrganization,

    LocalDate issueDate,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String credentialUrl
) {
    public CertificationSaveRequest {
        certificationName = trim(certificationName);
        issuingOrganization = trim(issuingOrganization);
        credentialUrl = trim(credentialUrl);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
