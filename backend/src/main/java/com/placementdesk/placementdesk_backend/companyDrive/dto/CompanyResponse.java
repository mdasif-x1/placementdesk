package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record CompanyResponse(
    Long id,
    String name,
    String website,
    String sector,
    String location,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
