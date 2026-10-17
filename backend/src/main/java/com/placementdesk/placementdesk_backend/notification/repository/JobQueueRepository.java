package com.placementdesk.placementdesk_backend.notification.repository;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface JobQueueRepository extends JpaRepository<JobQueue, Long> {

    @Query(
        "SELECT j.id FROM JobQueue j " +
        "WHERE ( " +
        "  (j.status = 'PENDING' AND j.runAfter <= :now AND (j.lockedUntil IS NULL OR j.lockedUntil < :now) AND j.attempts < :maxAttempts) " +
        "  OR " +
        "  (j.status = 'RUNNING' AND j.lockedUntil < :now AND j.attempts < :maxAttempts) " +
        ") " +
        "ORDER BY j.runAfter ASC"
    )
    List<Long> findCandidateJobIds(
        @Param("now") Instant now,
        @Param("maxAttempts") int maxAttempts,
        Pageable pageable
    );

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query(
        "UPDATE JobQueue j " +
        "SET j.status = 'RUNNING', " +
        "    j.lockedUntil = :leaseUntil, " +
        "    j.lockedBy = :workerClaimToken, " +
        "    j.attempts = j.attempts + 1, " +
        "    j.updatedAt = :now " +
        "WHERE j.id = :jobId " +
        "  AND j.attempts < :maxAttempts " +
        "  AND ( " +
        "    (j.status = 'PENDING' AND (j.lockedUntil IS NULL OR j.lockedUntil < :now)) " +
        "    OR " +
        "    (j.status = 'RUNNING' AND j.lockedUntil < :now) " +
        "  )"
    )
    int claimJobForExecution(
        @Param("jobId") Long jobId,
        @Param("workerClaimToken") String workerClaimToken,
        @Param("leaseUntil") Instant leaseUntil,
        @Param("maxAttempts") int maxAttempts,
        @Param("now") Instant now
    );

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query(
        "UPDATE JobQueue j " +
        "SET j.status = 'COMPLETED', " +
        "    j.lockedUntil = NULL, " +
        "    j.lockedBy = NULL, " +
        "    j.updatedAt = :now " +
        "WHERE j.id = :jobId " +
        "  AND j.status = 'RUNNING' " +
        "  AND j.lockedBy = :workerClaimToken"
    )
    int markJobCompleted(
        @Param("jobId") Long jobId,
        @Param("workerClaimToken") String workerClaimToken,
        @Param("now") Instant now
    );

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query(
        "UPDATE JobQueue j " +
        "SET j.status = 'PENDING', " +
        "    j.runAfter = :nextRunAfter, " +
        "    j.lockedUntil = NULL, " +
        "    j.lockedBy = NULL, " +
        "    j.lastError = :lastError, " +
        "    j.updatedAt = :now " +
        "WHERE j.id = :jobId " +
        "  AND j.status = 'RUNNING' " +
        "  AND j.lockedBy = :workerClaimToken"
    )
    int rescheduleJobWithBackoff(
        @Param("jobId") Long jobId,
        @Param("workerClaimToken") String workerClaimToken,
        @Param("nextRunAfter") Instant nextRunAfter,
        @Param("lastError") String lastError,
        @Param("now") Instant now
    );

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query(
        "UPDATE JobQueue j " +
        "SET j.status = 'FAILED', " +
        "    j.lockedUntil = NULL, " +
        "    j.lockedBy = NULL, " +
        "    j.lastError = :lastError, " +
        "    j.updatedAt = :now " +
        "WHERE j.id = :jobId " +
        "  AND j.status = 'RUNNING' " +
        "  AND j.lockedBy = :workerClaimToken"
    )
    int markJobFailed(
        @Param("jobId") Long jobId,
        @Param("workerClaimToken") String workerClaimToken,
        @Param("lastError") String lastError,
        @Param("now") Instant now
    );

    @org.springframework.transaction.annotation.Transactional
    @Modifying
    @Query(
        "UPDATE JobQueue j " +
        "SET j.status = 'FAILED', " +
        "    j.lockedUntil = NULL, " +
        "    j.lockedBy = NULL, " +
        "    j.lastError = :reapReason, " +
        "    j.updatedAt = :now " +
        "WHERE j.status = 'RUNNING' " +
        "  AND j.lockedUntil < :now " +
        "  AND j.attempts >= :maxAttempts"
    )
    int reapExpiredLeasesExceedingMaxAttempts(
        @Param("maxAttempts") int maxAttempts,
        @Param("reapReason") String reapReason,
        @Param("now") Instant now
    );

    Page<JobQueue> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    Page<JobQueue> findByStatusAndJobTypeOrderByCreatedAtDesc(String status, String jobType, Pageable pageable);
}
