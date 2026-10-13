package com.placementdesk.placementdesk_backend.studentProfile.dto;

import java.time.LocalDate;

public record CertificationResponse(
    Long id,
    String certificationName,
    String issuingOrganization,
    LocalDate issueDate,
    String credentialUrl,
    Integer displayOrder
) {
}
