package com.placementdesk.placementdesk_backend.companyDrive.scheduler;

import com.placementdesk.placementdesk_backend.companyDrive.service.CsvResultStagingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * T31: Scheduled cleanup of stale, unpublished CSV staging batches.
 * Runs every hour. Configurable retention via application property.
 * Never expires PUBLISHED batches.
 */
@Component
public class CsvStagingBatchExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(CsvStagingBatchExpiryScheduler.class);

    private final CsvResultStagingService csvResultStagingService;
    private final int retentionHours;

    public CsvStagingBatchExpiryScheduler(
        CsvResultStagingService csvResultStagingService,
        @Value("${placementdesk.csv-staging.retention-hours:48}") int retentionHours
    ) {
        this.csvResultStagingService = csvResultStagingService;
        this.retentionHours = retentionHours;
    }

    @Scheduled(cron = "0 0 * * * *") // Every hour at minute 0
    public void expireStaleBatches() {
        try {
            int expired = csvResultStagingService.expireOldUnpublishedBatches(retentionHours);
            if (expired > 0) {
                log.info("CSV staging batch expiry: expired {} stale batch(es) older than {} hours", expired, retentionHours);
            }
        } catch (Exception e) {
            log.error("CSV staging batch expiry job failed", e);
        }
    }
}
