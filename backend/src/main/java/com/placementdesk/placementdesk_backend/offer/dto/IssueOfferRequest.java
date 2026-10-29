package com.placementdesk.placementdesk_backend.offer.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record IssueOfferRequest(
    @NotNull(message = "driveId is required")
    Long driveId,

    @NotNull(message = "studentId is required")
    Long studentId,

    @NotBlank(message = "roleDesignation is required")
    @Size(max = 150, message = "roleDesignation cannot exceed 150 characters")
    String roleDesignation,

    @NotBlank(message = "compensationText is required")
    @Size(max = 255, message = "compensationText cannot exceed 255 characters")
    String compensationText,

    BigDecimal ctcAmount,

    BigDecimal baseSalary,

    BigDecimal bonusAmount,

    @Size(max = 150, message = "joiningLocation cannot exceed 150 characters")
    String joiningLocation,

    LocalDate tentativeJoiningDate,

    String offerLetterText,

    String offerCategory,

    @NotNull(message = "expiresAt is required")
    @Future(message = "expiresAt must be in the future")
    LocalDateTime expiresAt,

    String notes
) {}
