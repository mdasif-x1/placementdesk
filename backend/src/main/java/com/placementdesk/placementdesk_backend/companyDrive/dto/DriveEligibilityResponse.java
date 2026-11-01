package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.util.List;

public record DriveEligibilityResponse(
    Long driveId,
    boolean eligible,
    List<String> reasonCodes,
    Integer criteriaVersion,
    Long academicVersion
) {}
