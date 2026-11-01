package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompanySaveRequest(

    @NotBlank
    @Size(max = 200)
    String name,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Enter a valid URL starting with http:// or https://"
    )
    @Size(max = 500)
    String website,

    @Size(max = 120)
    String sector,

    @Size(max = 200)
    String location
) {
    public CompanySaveRequest {
        name = trim(name);
        website = trim(website);
        sector = trim(sector);
        location = trim(location);
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
