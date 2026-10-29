package com.placementdesk.placementdesk_backend.companyDrive.dto;

/**
 * Individual item in the drive completion readiness checklist (T48).
 */
public record ChecklistItem(
    String category,  // DRIVE, ROUNDS, RESULTS, SCHEDULES, OFFERS, REVIEWS
    String name,
    String status,    // PASSED, BLOCKING, WARNING
    String message,
    String details
) {}

