package com.placementdesk.placementdesk_backend.scheduling.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePanelMemberRequest(
    Long userId,

    @NotBlank(message = "Member name is required")
    @Size(max = 100, message = "Member name must not exceed 100 characters")
    String name,

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Size(max = 150, message = "Email must not exceed 150 characters")
    String email,

    @Size(max = 30, message = "Phone must not exceed 30 characters")
    String phone,

    @Size(max = 100, message = "Role title must not exceed 100 characters")
    String roleTitle,

    Boolean isActive
) {
}
