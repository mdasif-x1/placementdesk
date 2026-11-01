package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record DriveApplicationResponse(
    Long applicationId,
    Long driveId,
    String status,
    LocalDateTime appliedAt,
    Integer criteriaVersion,
    Long academicVersion,
    Long resumeVersionId
) {}
