package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StudentDriveResponse(
    Long driveId,
    String companyName,
    String title,
    String role,
    String location,
    BigDecimal packageLpa,
    String status,
    String eligibleBatch,
    String eligibleBranches,
    BigDecimal minimumCgpa,
    Integer maximumBacklogs,
    LocalDateTime applicationDeadline,
    Integer criteriaVersion
) {}
