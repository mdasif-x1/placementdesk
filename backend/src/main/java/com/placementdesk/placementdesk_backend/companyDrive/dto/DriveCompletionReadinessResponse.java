package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.util.List;

/**
 * Report evaluating whether a placement drive satisfies all cross-module completion criteria (T48).
 */
public record DriveCompletionReadinessResponse(
    Long driveId,
    String driveTitle,
    String companyName,
    String driveStatus,
    boolean canComplete,
    int blockingIssuesCount,
    int warningIssuesCount,
    List<ChecklistItem> items,
    DriveSummaryStats summary
) {}

