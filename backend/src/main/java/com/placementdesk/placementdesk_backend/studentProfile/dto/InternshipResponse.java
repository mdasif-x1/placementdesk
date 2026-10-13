package com.placementdesk.placementdesk_backend.studentProfile.dto;

import java.time.LocalDate;

public record InternshipResponse(
    Long id,
    String organizationName,
    String role,
    LocalDate startDate,
    LocalDate endDate,
    String description,
    Integer displayOrder
) {
}
