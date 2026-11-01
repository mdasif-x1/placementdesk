package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Durable background job runner implementing leased claims, bounded exponential retry/backoff,
 * stale-worker overwrite protection, attempt-budget invariant enforcement, and crashed-worker reaping.
 */
@Service
public class DurableJobRunner {

    private static final Logger log = LoggerFactory.getLogger(DurableJobRunner.class);

    private final JobQueueRepository jobQueueRepository;
    private final Map<String, JobHandler> handlerMap = new ConcurrentHashMap<>();

    @Value("${placementdesk.jobs.max-attempts:5}")
    private int maxAttempts;

    @Value("${placementdesk.jobs.lease-duration-seconds:120}")
    private int leaseDurationSeconds;

    @Value("${placementdesk.jobs.base-backoff-seconds:30}")
    private int baseBackoffSeconds;

    @Value("${placementdesk.jobs.batch-size:10}")
    private int batchSize;

    public DurableJobRunner(
        JobQueueRepository jobQueueRepository,
        List<JobHandler> handlers
    ) {
        this.jobQueueRepository = jobQueueRepository;
        for (JobHandler handler : handlers) {
            handlerMap.put(handler.getJobType().toUpperCase(), handler);
        }
    }

    @Scheduled(
        fixedDelayString = "${placementdesk.jobs.scheduler-delay-ms:10000}"
    )
    public void runSchedulerCycle() {
        Instant now = Instant.now();

        // 1. Reap crashed workers on final attempt
        try {
            reapExpiredLeases(now);
        } catch (Exception ex) {
            log.error("Failed to reap expired leases: {}", ex.getMessage(), ex);
        }

        // 2. Poll candidate IDs
        List<Long> candidateIds;
        try {
            candidateIds = jobQueueRepository.findCandidateJobIds(now, maxAttempts, PageRequest.of(0, batchSize));
        } catch (Exception ex) {
            log.error("Failed to poll candidate background job IDs: {}", ex.getMessage(), ex);
            return;
        }

        // 3. Process candidate jobs
        for (Long jobId : candidateIds) {
            processCandidateJob(jobId);
        }
    }

    public void reapExpiredLeases(Instant now) {
        int reaped = jobQueueRepository.reapExpiredLeasesExceedingMaxAttempts(
            maxAttempts,
            "Lease expired after reaching maximum attempts (worker crashed or timed out)",
            now
        );
        if (reaped > 0) {
            log.warn("Reaped {} crashed/timed-out background jobs to FAILED status", reaped);
        }
    }

    public void processCandidateJob(Long jobId) {
        Instant now = Instant.now();
        String workerClaimToken = "worker-" + UUID.randomUUID();
        Instant leaseUntil = now.plus(leaseDurationSeconds, ChronoUnit.SECONDS);

        // Atomic claim attempt
        int claimed = jobQueueRepository.claimJobForExecution(
            jobId,
            workerClaimToken,
            leaseUntil,
            maxAttempts,
            now
        );

        if (claimed == 0) {
            // Another worker claimed the job or attempt budget is exhausted
            return;
        }

        JobQueue job = jobQueueRepository.findById(jobId).orElse(null);
        if (job == null) {
            return;
        }

        JobHandler handler = handlerMap.get(job.getJobType().toUpperCase());
        if (handler == null) {
            log.error("No handler registered for job type: {}. Marking FAILED", job.getJobType());
            jobQueueRepository.markJobFailed(
                job.getId(),
                workerClaimToken,
                "No handler registered for job type: " + job.getJobType(),
                Instant.now()
            );
            return;
        }

        try {
            handler.handle(job);
            int completed = jobQueueRepository.markJobCompleted(job.getId(), workerClaimToken, Instant.now());
            if (completed == 0) {
                log.warn("Job {} completed by {} but lease was already reclaimed by another worker", job.getId(), workerClaimToken);
            }
        } catch (Exception ex) {
            handleFailure(job, workerClaimToken, ex);
        }
    }

    private void handleFailure(JobQueue job, String workerClaimToken, Exception exception) {
        Instant now = Instant.now();
        String errorMsg = exception.getMessage() != null ? exception.getMessage() : exception.getClass().getSimpleName();
        if (errorMsg.length() > 2000) {
            errorMsg = errorMsg.substring(0, 2000);
        }

        // job.getAttempts() was already incremented during claimJobForExecution
        if (job.getAttempts() >= maxAttempts) {
            log.error("Job {} reached max attempts ({}). Transitioning to FAILED: {}", job.getId(), job.getAttempts(), errorMsg);
            jobQueueRepository.markJobFailed(job.getId(), workerClaimToken, errorMsg, now);
        } else {
            // Exponential backoff: baseBackoff * 2^(attempts - 1), capped at 15 minutes
            long multiplier = 1L << Math.min(job.getAttempts() - 1, 10);
            long delaySeconds = Math.min(baseBackoffSeconds * multiplier, 900);
            Instant nextRunAfter = now.plus(delaySeconds, ChronoUnit.SECONDS);

            log.warn("Job {} failed on attempt {}/{} (retry in {}s): {}", job.getId(), job.getAttempts(), maxAttempts, delaySeconds, errorMsg);
            jobQueueRepository.rescheduleJobWithBackoff(job.getId(), workerClaimToken, nextRunAfter, errorMsg, now);
        }
    }
}
