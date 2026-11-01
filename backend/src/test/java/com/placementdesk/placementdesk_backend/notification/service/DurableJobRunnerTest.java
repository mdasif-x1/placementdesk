package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DurableJobRunnerTest {

    @Mock
    private JobQueueRepository jobQueueRepository;

    @Mock
    private JobHandler mockEmailHandler;

    private DurableJobRunner runner;

    @BeforeEach
    void setUp() {
        when(mockEmailHandler.getJobType()).thenReturn("EMAIL");
        runner = new DurableJobRunner(jobQueueRepository, List.of(mockEmailHandler));
        ReflectionTestUtils.setField(runner, "maxAttempts", 5);
        ReflectionTestUtils.setField(runner, "leaseDurationSeconds", 120);
        ReflectionTestUtils.setField(runner, "baseBackoffSeconds", 30);
    }

    @Test
    @DisplayName("Successful job execution should invoke handler and mark job completed")
    void successfulExecutionShouldMarkCompleted() throws Exception {
        Long jobId = 100L;
        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"test@example.com\"}", Instant.now());
        job.setId(jobId);
        job.setAttempts(1);

        when(jobQueueRepository.claimJobForExecution(eq(jobId), anyString(), any(), eq(5), any())).thenReturn(1);
        when(jobQueueRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(jobQueueRepository.markJobCompleted(eq(jobId), anyString(), any())).thenReturn(1);

        runner.processCandidateJob(jobId);

        verify(mockEmailHandler).handle(job);
        verify(jobQueueRepository).markJobCompleted(eq(jobId), anyString(), any());
    }

    @Test
    @DisplayName("Handler exception with attempts remaining should reschedule with backoff")
    void handlerExceptionBelowMaxAttemptsShouldReschedule() throws Exception {
        Long jobId = 101L;
        JobQueue job = new JobQueue("EMAIL", "{}", Instant.now());
        job.setId(jobId);
        job.setAttempts(2); // Attempt 2 of 5

        when(jobQueueRepository.claimJobForExecution(eq(jobId), anyString(), any(), eq(5), any())).thenReturn(1);
        when(jobQueueRepository.findById(jobId)).thenReturn(Optional.of(job));

        org.mockito.Mockito.doThrow(new RuntimeException("SMTP connection refused"))
            .when(mockEmailHandler).handle(job);

        runner.processCandidateJob(jobId);

        verify(jobQueueRepository).rescheduleJobWithBackoff(eq(jobId), anyString(), any(), eq("SMTP connection refused"), any());
        verify(jobQueueRepository, never()).markJobFailed(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Handler exception on final attempt should transition job to FAILED")
    void handlerExceptionOnMaxAttemptsShouldMarkFailed() throws Exception {
        Long jobId = 102L;
        JobQueue job = new JobQueue("EMAIL", "{}", Instant.now());
        job.setId(jobId);
        job.setAttempts(5); // Final attempt reached

        when(jobQueueRepository.claimJobForExecution(eq(jobId), anyString(), any(), eq(5), any())).thenReturn(1);
        when(jobQueueRepository.findById(jobId)).thenReturn(Optional.of(job));

        org.mockito.Mockito.doThrow(new RuntimeException("Fatal invalid address"))
            .when(mockEmailHandler).handle(job);

        runner.processCandidateJob(jobId);

        verify(jobQueueRepository).markJobFailed(eq(jobId), anyString(), eq("Fatal invalid address"), any());
        verify(jobQueueRepository, never()).rescheduleJobWithBackoff(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Unsupported job type should immediately mark job FAILED")
    void unsupportedJobTypeShouldMarkFailed() {
        Long jobId = 103L;
        JobQueue job = new JobQueue("UNKNOWN_TYPE", "{}", Instant.now());
        job.setId(jobId);
        job.setAttempts(1);

        when(jobQueueRepository.claimJobForExecution(eq(jobId), anyString(), any(), eq(5), any())).thenReturn(1);
        when(jobQueueRepository.findById(jobId)).thenReturn(Optional.of(job));

        runner.processCandidateJob(jobId);

        verify(jobQueueRepository).markJobFailed(eq(jobId), anyString(), eq("No handler registered for job type: UNKNOWN_TYPE"), any());
    }

    @Test
    @DisplayName("Email handler must execute outside any active database transaction")
    void handlerExecutesWithoutActiveTransaction() throws Exception {
        Long jobId = 104L;
        JobQueue job = new JobQueue("EMAIL", "{\"to\":\"test@example.com\"}", Instant.now());
        job.setId(jobId);
        job.setAttempts(1);

        when(jobQueueRepository.claimJobForExecution(eq(jobId), anyString(), any(), eq(5), any())).thenReturn(1);
        when(jobQueueRepository.findById(jobId)).thenReturn(Optional.of(job));
        when(jobQueueRepository.markJobCompleted(eq(jobId), anyString(), any())).thenReturn(1);

        final boolean[] txActiveInHandler = new boolean[1];
        org.mockito.Mockito.doAnswer(invocation -> {
            txActiveInHandler[0] = org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive();
            return null;
        }).when(mockEmailHandler).handle(job);

        runner.processCandidateJob(jobId);

        verify(mockEmailHandler).handle(job);
        org.junit.jupiter.api.Assertions.assertFalse(txActiveInHandler[0], "Handler should NOT execute inside an active database transaction");
    }
}
