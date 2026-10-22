package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record ReviewWorkItemResponse(
    Long id,
    Long driveId,
    String driveTitle,
    String companyName,
    Long roundId,
    Integer roundSequence,
    String roundName,
    Long downstreamRoundId,
    Integer downstreamRoundSequence,
    String downstreamRoundName,
    Long studentId,
    String studentName,
    String studentEmail,
    String studentRoll,
    Long applicationId,
    String issueType,
    String reason,
    String status,
    String resolutionNotes,
    String resolvedByEmail,
    LocalDateTime resolvedAt,
    LocalDateTime createdAt
) {}
