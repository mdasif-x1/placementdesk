package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;

@Service
public class JobQueueService {

    private static final Logger log = LoggerFactory.getLogger(JobQueueService.class);

    private final JobQueueRepository jobQueueRepository;
    private final PlatformTransactionManager transactionManager;

    public JobQueueService(JobQueueRepository jobQueueRepository) {
        this(jobQueueRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public JobQueueService(
        JobQueueRepository jobQueueRepository,
        @org.springframework.beans.factory.annotation.Autowired(required = false) PlatformTransactionManager transactionManager
    ) {
        this.jobQueueRepository = jobQueueRepository;
        this.transactionManager = transactionManager;
    }

    public JobQueue enqueue(String jobType, String payload, Instant runAfter) {
        Instant effectiveRunAfter = runAfter != null ? runAfter : Instant.now();
        JobQueue job = new JobQueue(jobType, payload, effectiveRunAfter);
        return jobQueueRepository.save(job);
    }

    /**
     * Enqueues a job strictly after the active business transaction commits.
     * If the transaction rolls back, the job is discarded.
     * Note: Dual-write trade-off: not atomic if JVM crashes immediately after DB commit before afterCommit runs.
     */
    public void enqueueAfterCommit(String jobType, String payload, Instant runAfter) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        if (transactionManager != null) {
                            TransactionTemplate tx = new TransactionTemplate(transactionManager);
                            tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                            tx.executeWithoutResult(status -> enqueue(jobType, payload, runAfter));
                        } else {
                            enqueue(jobType, payload, runAfter);
                        }
                    } catch (Exception ex) {
                        log.error("Failed to enqueue job {} after transaction commit: {}", jobType, ex.getMessage(), ex);
                    }
                }
            });
        } else {
            enqueue(jobType, payload, runAfter);
        }
    }
}
