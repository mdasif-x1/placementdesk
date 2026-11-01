package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.Size;

/**
 * Request payload for completing a placement drive (T48).
 */
public record CompleteDriveRequest(
    @Size(max = 1000, message = "notes cannot exceed 1000 characters")
    String notes,

    Boolean force
) {}

