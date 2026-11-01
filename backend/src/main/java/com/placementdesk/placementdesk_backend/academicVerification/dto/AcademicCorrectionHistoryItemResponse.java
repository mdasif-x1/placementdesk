package com.placementdesk.placementdesk_backend.academicVerification.dto;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;

import java.time.LocalDateTime;

public record AcademicCorrectionHistoryItemResponse(
    Long id,
    Long baseSubmissionVersion,
    AcademicCorrectionValuesResponse verifiedValues,
    AcademicCorrectionValuesResponse proposedValues,
    String correctionReason,
    AcademicCorrectionStatus status,
    LocalDateTime requestedAt,
    LocalDateTime reviewedAt,
    String decisionReason,
    String reviewerName
) {
}
