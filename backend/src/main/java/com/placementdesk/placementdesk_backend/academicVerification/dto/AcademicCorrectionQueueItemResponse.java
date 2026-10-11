package com.placementdesk.placementdesk_backend.academicVerification.dto;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;

import java.time.LocalDateTime;

public record AcademicCorrectionQueueItemResponse(
    Long id,
    Long lockVersion,
    String studentName,
    String rollNumber,
    String studentEmail,
    String branch,
    String batch,
    Long baseSubmissionVersion,
    AcademicCorrectionValuesResponse verifiedValues,
    AcademicCorrectionValuesResponse proposedValues,
    String correctionReason,
    AcademicCorrectionStatus status,
    LocalDateTime requestedAt
) {
}
