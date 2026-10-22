package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;

public record StudentRoundTimelineItem(
    Long roundId,
    Integer roundSequence,
    String roundName,
    String roundType,
    String description,
    String roundStatus,
    boolean resultsPublished,
    LocalDateTime publishedAt,
    String studentResultStatus,
    String studentScore,
    String displayCopy,
    String nextStepAdvice,
    boolean isCorrected,
    String correctionSummary
) {
    public StudentRoundTimelineItem(
        Long roundId,
        Integer roundSequence,
        String roundName,
        String roundType,
        String description,
        String roundStatus,
        boolean resultsPublished,
        LocalDateTime publishedAt,
        String studentResultStatus,
        String studentScore,
        String displayCopy,
        String nextStepAdvice
    ) {
        this(
            roundId,
            roundSequence,
            roundName,
            roundType,
            description,
            roundStatus,
            resultsPublished,
            publishedAt,
            studentResultStatus,
            studentScore,
            displayCopy,
            nextStepAdvice,
            false,
            null
        );
    }
}
