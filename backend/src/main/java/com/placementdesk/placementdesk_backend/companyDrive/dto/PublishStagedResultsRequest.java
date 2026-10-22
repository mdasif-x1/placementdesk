package com.placementdesk.placementdesk_backend.companyDrive.dto;

import jakarta.validation.constraints.NotNull;

public record PublishStagedResultsRequest(
    @NotNull(message = "Batch version is required for optimistic locking")
    Integer batchVersion,

    Long roundVersion
) {}
