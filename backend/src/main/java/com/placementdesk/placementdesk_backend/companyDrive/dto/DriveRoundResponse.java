package com.placementdesk.placementdesk_backend.companyDrive.dto;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;

import java.time.LocalDateTime;

public record DriveRoundResponse(
    Long id,
    Long driveId,
    Integer roundSequence,
    String name,
    String roundType,
    String description,
    String prerequisiteRule,
    String status,
    boolean resultsPublished,
    LocalDateTime publishedAt,
    long totalParticipants,
    long qualifiedCount,
    LocalDateTime createdAt
) {
    public static DriveRoundResponse fromEntity(
        DriveRound round,
        long totalParticipants,
        long qualifiedCount
    ) {
        return new DriveRoundResponse(
            round.getId(),
            round.getDrive().getId(),
            round.getRoundSequence(),
            round.getName(),
            round.getRoundType(),
            round.getDescription(),
            round.getPrerequisiteRule(),
            round.getStatus(),
            round.isResultsPublished(),
            round.getPublishedAt(),
            totalParticipants,
            qualifiedCount,
            round.getCreatedAt()
        );
    }
}
