package com.placementdesk.placementdesk_backend.companyDrive.dto;

/**
 * Summary metrics of a drive across applications, rounds, results, and offers (T48).
 */
public record DriveSummaryStats(
    long totalApplications,
    int totalRounds,
    int finalQualifiedCandidates,
    long totalOffers,
    long acceptedOffers,
    long rejectedOffers,
    long deferredOffers,
    long withdrawnOffers,
    long expiredOffers,
    long pendingOffers
) {}

