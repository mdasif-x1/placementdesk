package com.placementdesk.placementdesk_backend.dashboard.dto;

import java.time.LocalDateTime;
import java.util.List;

public record StudentDashboardSummaryResponse(
    ProfileSummaryDto profile,
    AcademicSummaryDto academics,
    ActiveDrivesSummaryDto activeDrives,
    UpcomingScheduleSummaryDto upcomingSchedule,
    OffersSummaryDto offers
) {
    public record ProfileSummaryDto(
        String profileState,
        int completenessPercentage,
        boolean isComplete,
        List<String> missingRequiredSections,
        String nextAction,
        String targetUrl
    ) {}

    public record AcademicSummaryDto(
        String status,
        String statusLabel,
        boolean hasPendingCorrection,
        String targetUrl
    ) {}

    public record ActiveDrivesSummaryDto(
        long eligibleCount,
        long urgentDeadlineCount,
        String targetUrl
    ) {}

    public record UpcomingScheduleSummaryDto(
        long count,
        NextInterviewDto nextInterview,
        String targetUrl
    ) {}

    public record NextInterviewDto(
        Long allocationId,
        String companyName,
        String roundName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String roomName,
        String panelName,
        String targetUrl
    ) {}

    public record OffersSummaryDto(
        long pendingCount,
        long acceptedCount,
        boolean hasExpiringSoon,
        LocalDateTime nextExpiry,
        String targetUrl
    ) {}
}
