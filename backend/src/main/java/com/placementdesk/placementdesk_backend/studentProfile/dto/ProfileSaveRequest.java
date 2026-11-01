package com.placementdesk.placementdesk_backend.studentProfile.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Set;

public record ProfileSaveRequest(

    @Size(max = 255)
    String fullName,

    @Pattern(
        regexp = "^$|^\\+?[1-9][0-9]{7,14}$",
        message = "Enter a valid phone number with country code, for example +919876543210"
    )
    String phoneNumber,

    @Size(max = 100)
    String branch,

    @Size(max = 20)
    String batch,

    @Size(max = 30)
    Set<@NotBlank @Size(max = 80) String> skills,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String githubUrl,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String linkedinUrl,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String portfolioUrl,

    @Size(max = 20)
    List<@Valid ProjectSaveRequest> projects,

    @Size(max = 20)
    List<@Valid InternshipSaveRequest> internships,

    @Size(max = 20)
    List<@Valid CertificationSaveRequest> certifications
) {
    public ProfileSaveRequest {
        phoneNumber = normalizePhone(phoneNumber);
        githubUrl = normalizeUrl(githubUrl);
        linkedinUrl = normalizeUrl(linkedinUrl);
        portfolioUrl = normalizeUrl(portfolioUrl);
    }

    private static String normalizePhone(String value) {
        if (value == null) {
            return null;
        }

        return value.trim().replaceAll("[\\s()-]", "");
    }

    private static String normalizeUrl(String value) {
        if (value == null) {
            return null;
        }

        return value.trim();
    }
}
