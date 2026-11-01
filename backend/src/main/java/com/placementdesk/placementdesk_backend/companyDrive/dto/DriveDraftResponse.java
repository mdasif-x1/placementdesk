package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record DriveDraftResponse(
    Long id,
    Long companyId,
    String companyName,
    String title,
    String role,
    String location,
    BigDecimal packageLpa,
    String eligibleBatch,
    List<String> eligibleBranches,
    BigDecimal minimumCgpa,
    Integer maximumBacklogs,
    LocalDateTime applicationDeadline,
    String description,
    String attachmentUrl,
    String status,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {
}
