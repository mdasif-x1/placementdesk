package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record ResultCorrectionResponse(
    Long correctionId,
    Long resultId,
    Long roundId,
    Integer roundSequence,
    String roundName,
    Long studentId,
    String studentName,
    String studentEmail,
    String studentRoll,
    Integer versionNumber,
    String oldStatus,
    String newStatus,
    String oldScore,
    String newScore,
    String reason,
    String requestedByEmail,
    LocalDateTime createdAt
) {}
