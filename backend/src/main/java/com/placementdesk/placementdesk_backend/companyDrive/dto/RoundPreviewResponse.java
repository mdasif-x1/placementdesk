package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.util.List;

public record RoundPreviewResponse(
    Long driveId,
    Long roundId,
    Integer roundSequence,
    String roundName,
    long totalParticipants,
    long evaluatedCount,
    long unevaluatedCount,
    long shortlistedCount,
    long rejectedCount,
    long onHoldCount,
    long attendedCount,
    long absentCount,
    List<String> warnings
) {
}
