package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobQueueServiceTest {

    @Mock
    private JobQueueRepository jobQueueRepository;

    @Test
    @DisplayName("enqueue should directly save JobQueue entity when called outside transaction")
    void enqueueOutsideTransactionShouldSaveDirectly() {
        JobQueueService service = new JobQueueService(jobQueueRepository);
        JobQueue expected = new JobQueue("EMAIL", "{}", Instant.now());
        when(jobQueueRepository.save(any(JobQueue.class))).thenReturn(expected);

        service.enqueue("EMAIL", "{}", Instant.now());

        verify(jobQueueRepository).save(any(JobQueue.class));
    }

    @Test
    @DisplayName("enqueueAfterCommit should register transaction synchronization and trigger save on afterCommit")
    void enqueueAfterCommitShouldExecuteOnCommit() {
        JobQueueService service = new JobQueueService(jobQueueRepository);

        TransactionSynchronizationManager.initSynchronization();
        try {
            service.enqueueAfterCommit("EMAIL", "{}", Instant.now());

            // Trigger afterCommit on all registered synchronizations
            for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
                sync.afterCommit();
            }

            verify(jobQueueRepository).save(any(JobQueue.class));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
