
package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record DriveDeadlineExtensionRequest(

    @NotNull(message = "New deadline is required")
    @Future(message = "New deadline must be in the future")
    LocalDateTime newDeadline,

    @NotBlank(message = "Reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    String reason

) {
}
