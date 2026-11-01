package com.placementdesk.placementdesk_backend.companyDrive.dto;

public record CsvStagingRowResponse(
    Long rowId,
    int rowIndex,
    Long applicationId,
    String studentRoll,
    String status,
    String note,
    boolean valid,
    String errorMessage
) {}
