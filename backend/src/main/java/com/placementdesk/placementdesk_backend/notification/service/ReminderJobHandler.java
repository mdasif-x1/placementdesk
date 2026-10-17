package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Handles REMINDER background jobs.
 * Supports reminder suppression for cancelled or stale drives as required by Day 12 T23 & T24.
 */
@Component
public class ReminderJobHandler implements JobHandler {

    private static final Logger log = LoggerFactory.getLogger(ReminderJobHandler.class);

    private final DriveDraftRepository driveRepository;
    private final ObjectMapper objectMapper;

    public ReminderJobHandler(
        DriveDraftRepository driveRepository,
        ObjectMapper objectMapper
    ) {
        this.driveRepository = driveRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getJobType() {
        return "REMINDER";
    }

    @Override
    public void handle(JobQueue job) throws Exception {
        if (job.getPayload() == null || job.getPayload().isBlank()) {
            throw new IllegalArgumentException("Reminder payload cannot be blank");
        }

        JsonNode payload = objectMapper.readTree(job.getPayload());
        Long driveId = payload.has("driveId") && !payload.get("driveId").isNull()
            ? payload.get("driveId").asLong()
            : null;

        if (driveId != null) {
            Optional<DriveDraft> driveOpt = driveRepository.findById(driveId);
            if (driveOpt.isEmpty()) {
                log.info("Suppressing reminder for non-existent driveId {}. Job {}", driveId, job.getId());
                return;
            }

            DriveDraft drive = driveOpt.get();
            String status = drive.getStatus();

            // Suppress reminder if drive was cancelled, put on hold, closed, or draft
            if ("CANCELLED".equalsIgnoreCase(status) || "ON_HOLD".equalsIgnoreCase(status) || "DRAFT".equalsIgnoreCase(status)) {
                log.info("Suppressing reminder for drive {} because status is {}. Job {}", driveId, status, job.getId());
                return;
            }

            // Suppress if deadline has already passed (stale reminder)
            if (drive.getApplicationDeadline() != null && drive.getApplicationDeadline().isBefore(LocalDateTime.now())) {
                log.info("Suppressing reminder for drive {} because application deadline {} has already passed. Job {}",
                    driveId, drive.getApplicationDeadline(), job.getId());
                return;
            }
        }

        log.info("Processed active reminder job {}", job.getId());
    }
}
