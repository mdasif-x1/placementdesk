package com.placementdesk.placementdesk_backend.notification.dto;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;

import java.time.Instant;

public record FailedJobResponse(
    Long id,
    String jobType,
    int attempts,
    String lastError,
    Instant runAfter,
    Instant createdAt,
    Instant updatedAt
) {
    public static FailedJobResponse fromEntity(JobQueue job) {
        return new FailedJobResponse(
            job.getId(),
            job.getJobType(),
            job.getAttempts(),
            job.getLastError(),
            job.getRunAfter(),
            job.getCreatedAt(),
            job.getUpdatedAt()
        );
    }
}
