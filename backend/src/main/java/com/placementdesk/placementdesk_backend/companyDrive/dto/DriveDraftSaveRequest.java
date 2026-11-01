package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DriveDraftSaveRequest(

    @NotNull
    Long companyId,

    @Size(max = 200)
    String title,

    @Size(max = 150)
    String role,

    @Size(max = 200)
    String location,

    // Package is display information only; eligibility must not use it.
    @DecimalMin("0.0")
    @Digits(integer = 6, fraction = 2)
    BigDecimal packageLpa,

    @Size(max = 20)
    String eligibleBatch,

    @Size(max = 30)
    List<@NotBlank @Size(max = 100) String> eligibleBranches,

    @DecimalMin("0.0")
    @DecimalMax("10.0")
    @Digits(integer = 2, fraction = 2)
    BigDecimal minimumCgpa,

    @PositiveOrZero
    Integer maximumBacklogs,

    LocalDateTime applicationDeadline,

    @Size(max = 5000)
    String description,

    @Pattern(
        regexp = "^$|^https?://[^\\s]+$",
        message = "Attachment URL must start with http:// or https://"
    )
    @Size(max = 1000)
    String attachmentUrl
) {
    public DriveDraftSaveRequest {
        title = trim(title);
        role = trim(role);
        location = trim(location);
        eligibleBatch = trim(eligibleBatch);
        description = trim(description);
        attachmentUrl = trim(attachmentUrl);

        if (eligibleBranches != null) {
            eligibleBranches = eligibleBranches.stream()
                .map(DriveDraftSaveRequest::trim)
                .toList();
        }
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
