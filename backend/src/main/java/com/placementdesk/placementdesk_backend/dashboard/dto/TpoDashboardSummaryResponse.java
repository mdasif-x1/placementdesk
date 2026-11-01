package com.placementdesk.placementdesk_backend.dashboard.dto;

public record TpoDashboardSummaryResponse(
    AccountApprovalsSummaryDto accountApprovals,
    AcademicReviewsSummaryDto academicReviews,
    DrivesSummaryDto drives,
    ReliabilitySummaryDto reliability,
    OffersSummaryDto offers,
    OperationsSummaryDto operations
) {
    public record AccountApprovalsSummaryDto(
        long pendingCount,
        String actionLabel,
        String targetUrl
    ) {}

    public record AcademicReviewsSummaryDto(
        long pendingVerificationCount,
        long pendingCorrectionCount,
        long totalPendingCount,
        String actionLabel,
        String targetUrl
    ) {}

    public record DrivesSummaryDto(
        long activePublishedCount,
        long draftsCount,
        long completedCount,
        String actionLabel,
        String targetUrl
    ) {}

    public record ReliabilitySummaryDto(
        long openIssuesCount,
        boolean hasActionRequired,
        String actionLabel,
        String targetUrl
    ) {}

    public record OffersSummaryDto(
        long pendingDecisionCount,
        long acceptedCount,
        long withdrawnCount,
        String actionLabel,
        String targetUrl
    ) {}

    public record OperationsSummaryDto(
        long activeSessionsCount,
        long completedSessionsCount,
        String actionLabel,
        String targetUrl
    ) {}
}
