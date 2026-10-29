package com.placementdesk.placementdesk_backend.notification.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Handles REMINDER background jobs.
 * Supports reminder suppression for:
 * 1. Cancelled or stale drives (Day 12 T23 & T24).
 * 2. Superseded or cancelled interview schedule allocations (Day 20 T40).
 */
@Component
public class ReminderJobHandler implements JobHandler {

    private static final Logger log = LoggerFactory.getLogger(ReminderJobHandler.class);

    private final DriveDraftRepository driveRepository;
    private final InterviewAllocationRepository allocationRepository;
    private final ObjectMapper objectMapper;

    @Autowired
    public ReminderJobHandler(
        DriveDraftRepository driveRepository,
        @Autowired(required = false) InterviewAllocationRepository allocationRepository,
        ObjectMapper objectMapper
    ) {
        this.driveRepository = driveRepository;
        this.allocationRepository = allocationRepository;
        this.objectMapper = objectMapper;
    }

    public ReminderJobHandler(
        DriveDraftRepository driveRepository,
        ObjectMapper objectMapper
    ) {
        this(driveRepository, null, objectMapper);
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

        // 1. Check Drive Reminders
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

        // 2. Check Interview Schedule Reminders (T40)
        Long allocationId = payload.has("allocationId") && !payload.get("allocationId").isNull()
            ? payload.get("allocationId").asLong()
            : null;

        if (allocationId != null && allocationRepository != null) {
            Optional<InterviewAllocation> allocOpt = allocationRepository.findById(allocationId);
            if (allocOpt.isEmpty()) {
                log.info("Suppressing reminder for non-existent allocationId {}. Job {}", allocationId, job.getId());
                return;
            }

            InterviewAllocation alloc = allocOpt.get();

            // Suppress reminder if interview slot was cancelled
            if ("CANCELLED".equalsIgnoreCase(alloc.getStatus())) {
                log.info("Suppressing reminder for allocation {} because status is CANCELLED. Job {}", allocationId, job.getId());
                return;
            }

            // Suppress reminder if allocation is unpublished
            if (!alloc.isPublished()) {
                log.info("Suppressing reminder for allocation {} because it is unpublished draft. Job {}", allocationId, job.getId());
                return;
            }

            // Suppress stale reminders from superseded schedule versions (T40)
            if (payload.has("scheduleVersion") && !payload.get("scheduleVersion").isNull()) {
                int jobVersion = payload.get("scheduleVersion").asInt();
                if (alloc.getScheduleVersion() > jobVersion) {
                    log.info("Suppressing stale reminder for allocation {} because job version {} has been superseded by version {}. Job {}",
                        allocationId, jobVersion, alloc.getScheduleVersion(), job.getId());
                    return;
                }
            }

            // Suppress if interview start time has already passed
            if (alloc.getStartTime() != null && alloc.getStartTime().isBefore(LocalDateTime.now())) {
                log.info("Suppressing reminder for allocation {} because interview start time {} has already passed. Job {}",
                    allocationId, alloc.getStartTime(), job.getId());
                return;
            }
        }

        log.info("Processed active reminder job {}", job.getId());
    }
}
