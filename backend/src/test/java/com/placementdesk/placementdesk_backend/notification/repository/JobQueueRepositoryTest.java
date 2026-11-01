package com.placementdesk.placementdesk_backend.notification.repository;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration and slice test for JobQueueRepository.
 *
 * NOTE ON TEST SCOPE:
 * These tests execute real JPQL queries against an in-memory H2 database in MySQL compatibility mode.
 * They verify entity mappings, parameter binding, state transitions, atomic update query semantics,
 * and attempt-budget invariants. They do NOT test multi-JVM process concurrency or live MySQL 8.4
 * InnoDB table locking.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JobQueueRepositoryTest {

    @Autowired
    private JobQueueRepository repository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Candidate polling should return pending jobs whose run_after has arrived and exclude locked jobs")
    void findCandidateJobIdsShouldOnlyReturnEligibleJobs() {
        Instant now = Instant.now();

        // 1. Eligible pending job
        JobQueue eligible = new JobQueue("EMAIL", "{\"to\":\"user@example.com\"}", now.minus(5, ChronoUnit.SECONDS));
        entityManager.persist(eligible);

        // 2. Future pending job (not eligible yet)
        JobQueue future = new JobQueue("EMAIL", "{\"to\":\"user2@example.com\"}", now.plus(1, ChronoUnit.HOURS));
        entityManager.persist(future);

        // 3. Pending job that is currently locked by a valid lease
        JobQueue lockedPending = new JobQueue("EMAIL", "{\"to\":\"user3@example.com\"}", now.minus(5, ChronoUnit.SECONDS));
        lockedPending.setLockedUntil(now.plus(1, ChronoUnit.MINUTES));
        lockedPending.setLockedBy("worker-active");
        entityManager.persist(lockedPending);

        // 4. Pending job whose attempt budget is already exhausted (must be excluded)
        JobQueue exhausted = new JobQueue("EMAIL", "{\"to\":\"user4@example.com\"}", now.minus(5, ChronoUnit.SECONDS));
        exhausted.setAttempts(5);
        entityManager.persist(exhausted);

        // 5. Expired running job whose attempt budget remains (eligible for reclaim)
        JobQueue expiredRunning = new JobQueue("REMINDER", "{\"reminderId\":101}", now.minus(10, ChronoUnit.MINUTES));
        expiredRunning.setStatus("RUNNING");
        expiredRunning.setAttempts(2);
        expiredRunning.setLockedUntil(now.minus(1, ChronoUnit.MINUTES));
        expiredRunning.setLockedBy("worker-crashed");
        entityManager.persist(expiredRunning);

        entityManager.flush();
        entityManager.clear();

        List<Long> candidates = repository.findCandidateJobIds(now, 5, PageRequest.of(0, 10));

        assertEquals(2, candidates.size());
        assertTrue(candidates.contains(eligible.getId()));
        assertTrue(candidates.contains(expiredRunning.getId()));
        assertFalse(candidates.contains(future.getId()));
        assertFalse(candidates.contains(lockedPending.getId()));
        assertFalse(candidates.contains(exhausted.getId()));
    }

    @Test
    @DisplayName("Atomic lease claim should succeed when budget remains and increment attempts")
    void claimJobForExecutionShouldIncrementAttemptsAndSetLease() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"test@example.com\"}", now.minus(1, ChronoUnit.MINUTES));
        job.setAttempts(1);
        entityManager.persist(job);
        entityManager.flush();
        entityManager.clear();

        Instant leaseUntil = now.plus(2, ChronoUnit.MINUTES);
        int updated = repository.claimJobForExecution(job.getId(), "worker-claim-token-1", leaseUntil, 5, now);

        assertEquals(1, updated);

        JobQueue claimed = repository.findById(job.getId()).orElseThrow();
        assertEquals("RUNNING", claimed.getStatus());
        assertEquals("worker-claim-token-1", claimed.getLockedBy());
        assertEquals(2, claimed.getAttempts());
        assertEquals(leaseUntil, claimed.getLockedUntil());
    }

    @Test
    @DisplayName("Atomic lease claim must fail if attempts already reached max_attempts")
    void claimJobForExecutionShouldFailWhenAttemptBudgetExhausted() {
        Instant now = Instant.now();
        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"test@example.com\"}", now.minus(1, ChronoUnit.MINUTES));
        job.setAttempts(5);
        entityManager.persist(job);
        entityManager.flush();
        entityManager.clear();

        int updated = repository.claimJobForExecution(job.getId(), "worker-2", now.plus(2, ChronoUnit.MINUTES), 5, now);

        assertEquals(0, updated);

        JobQueue unchanged = repository.findById(job.getId()).orElseThrow();
        assertEquals("PENDING", unchanged.getStatus());
        assertEquals(5, unchanged.getAttempts());
        assertNull(unchanged.getLockedBy());
    }

    @Test
    @DisplayName("Slow worker with expired claim token cannot mark job completed")
    void markJobCompletedShouldRejectStaleWorkerToken() {
        Instant now = Instant.now();
        JobQueue job = new JobQueue("EMAIL", "{}", now);
        job.setStatus("RUNNING");
        job.setLockedBy("worker-newer-owner");
        entityManager.persist(job);
        entityManager.flush();
        entityManager.clear();

        // Stale worker attempts to mark completed with old token
        int updated = repository.markJobCompleted(job.getId(), "worker-stale-owner", now);

        assertEquals(0, updated);

        JobQueue current = repository.findById(job.getId()).orElseThrow();
        assertEquals("RUNNING", current.getStatus());
        assertEquals("worker-newer-owner", current.getLockedBy());
    }

    @Test
    @DisplayName("Reschedule with backoff should reset status to PENDING and clear lease")
    void rescheduleJobWithBackoffShouldResetLeaseAndSetNextRun() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        JobQueue job = new JobQueue("EMAIL", "{}", now);
        job.setStatus("RUNNING");
        job.setAttempts(1);
        job.setLockedBy("worker-owner-1");
        job.setLockedUntil(now.plus(2, ChronoUnit.MINUTES));
        entityManager.persist(job);
        entityManager.flush();
        entityManager.clear();

        Instant nextRun = now.plus(30, ChronoUnit.SECONDS);
        int updated = repository.rescheduleJobWithBackoff(job.getId(), "worker-owner-1", nextRun, "SMTP connection timed out", now);

        assertEquals(1, updated);

        JobQueue res = repository.findById(job.getId()).orElseThrow();
        assertEquals("PENDING", res.getStatus());
        assertNull(res.getLockedBy());
        assertNull(res.getLockedUntil());
        assertEquals("SMTP connection timed out", res.getLastError());
        assertEquals(nextRun, res.getRunAfter());
    }

    @Test
    @DisplayName("Crashed worker on final attempt should be reaped to FAILED")
    void reapExpiredLeasesExceedingMaxAttemptsShouldTransitionCrashedWorkerToFailed() {
        Instant now = Instant.now();

        // Crashed worker on attempt 5 with expired lease
        JobQueue crashedFinal = new JobQueue("CLEANUP", "{}", now.minus(1, ChronoUnit.HOURS));
        crashedFinal.setStatus("RUNNING");
        crashedFinal.setAttempts(5);
        crashedFinal.setLockedUntil(now.minus(10, ChronoUnit.SECONDS));
        crashedFinal.setLockedBy("worker-dead");
        entityManager.persist(crashedFinal);

        // Crashed worker on attempt 2 (should NOT be reaped to FAILED; it can be reclaimed)
        JobQueue crashedReclaimable = new JobQueue("CLEANUP", "{}", now.minus(1, ChronoUnit.HOURS));
        crashedReclaimable.setStatus("RUNNING");
        crashedReclaimable.setAttempts(2);
        crashedReclaimable.setLockedUntil(now.minus(10, ChronoUnit.SECONDS));
        crashedReclaimable.setLockedBy("worker-dead-2");
        entityManager.persist(crashedReclaimable);

        entityManager.flush();
        entityManager.clear();

        int reaped = repository.reapExpiredLeasesExceedingMaxAttempts(
            5,
            "Lease expired after reaching maximum attempts (worker crashed or timed out)",
            now
        );

        assertEquals(1, reaped);

        JobQueue reapedJob = repository.findById(crashedFinal.getId()).orElseThrow();
        assertEquals("FAILED", reapedJob.getStatus());
        assertNull(reapedJob.getLockedBy());
        assertNull(reapedJob.getLockedUntil());
        assertEquals("Lease expired after reaching maximum attempts (worker crashed or timed out)", reapedJob.getLastError());

        JobQueue reclaimableJob = repository.findById(crashedReclaimable.getId()).orElseThrow();
        assertEquals("RUNNING", reclaimableJob.getStatus()); // still reclaimable
    }

    @Test
    @DisplayName("TPO failed jobs query should return failed jobs paginated and sorted by createdAt desc")
    void findByStatusOrderByCreatedAtDescShouldReturnFailedJobs() {
        JobQueue failed1 = new JobQueue("EMAIL", "{}", Instant.now());
        failed1.setStatus("FAILED");
        entityManager.persist(failed1);

        JobQueue failed2 = new JobQueue("REMINDER", "{}", Instant.now());
        failed2.setStatus("FAILED");
        entityManager.persist(failed2);

        JobQueue pending = new JobQueue("EMAIL", "{}", Instant.now());
        pending.setStatus("PENDING");
        entityManager.persist(pending);

        entityManager.flush();
        entityManager.clear();

        Page<JobQueue> page = repository.findByStatusOrderByCreatedAtDesc("FAILED", PageRequest.of(0, 10));

        assertEquals(2, page.getTotalElements());
        assertTrue(page.getContent().stream().allMatch(j -> "FAILED".equals(j.getStatus())));
    }
}
