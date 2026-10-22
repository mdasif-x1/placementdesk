package com.placementdesk.placementdesk_backend.companyDrive.dto;

import java.time.LocalDateTime;
import java.util.List;

public record CsvStagingBatchResponse(
    Long batchId,
    Long roundId,
    Integer roundSequence,
    String roundName,
    String originalFilename,
    int totalRows,
    int validRows,
    int invalidRows,
    String status,
    Integer version,
    LocalDateTime createdAt,
    List<CsvStagingRowResponse> rows
) {}
