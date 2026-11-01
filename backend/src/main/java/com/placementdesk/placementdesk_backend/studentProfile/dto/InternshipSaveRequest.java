package com.placementdesk.placementdesk_backend.studentProfile.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record InternshipSaveRequest(

    @NotBlank
    @Size(max = 200)
    String organizationName,

    @NotBlank
    @Size(max = 150)
    String role,

    @NotNull
    LocalDate startDate,

    LocalDate endDate,

    @Size(max = 1000)
    String description
) {
    public InternshipSaveRequest {
        organizationName = trim(organizationName);
        role = trim(role);
        description = trim(description);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
