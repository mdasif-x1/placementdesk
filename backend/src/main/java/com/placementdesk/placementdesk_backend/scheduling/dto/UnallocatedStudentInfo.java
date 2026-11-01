package com.placementdesk.placementdesk_backend.scheduling.dto;

public record UnallocatedStudentInfo(
    Long studentId,
    String fullName,
    String rollNumber,
    String email,
    String reason,
    String diagnostic
) {}
