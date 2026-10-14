
package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record DriveLifecycleResponse(
    Long driveId,
    String title,
    String status,
    Integer criteriaVersion,
    LocalDateTime applicationDeadline
) {
}
