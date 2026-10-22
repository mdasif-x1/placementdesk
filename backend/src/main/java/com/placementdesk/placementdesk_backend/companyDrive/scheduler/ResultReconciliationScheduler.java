package com.placementdesk.placementdesk_backend.companyDrive.scheduler;

import com.placementdesk.placementdesk_backend.companyDrive.service.ResultReconciliationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * T34: Scheduled result reconciliation job.
 * Detects impossible state combinations and flags downstream review work items.
 * Idempotent, bounded, and non-destructive.
 */
@Component
public class ResultReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(ResultReconciliationScheduler.class);

    private final ResultReconciliationService reconciliationService;

    public ResultReconciliationScheduler(ResultReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Scheduled(cron = "${placementdesk.reconciliation.cron:0 0 */4 * * *}") // Every 4 hours
    public void runReconciliationJob() {
        try {
            var report = reconciliationService.reconcileAllDrives();
            if (report.discrepanciesDetected() > 0) {
                log.warn(
                    "Result reconciliation detected {} discrepancy(ies): {} newly flagged, {} previously open.",
                    report.discrepanciesDetected(),
                    report.newItemsFlagged(),
                    report.alreadyFlaggedItems()
                );
            }
        } catch (Exception e) {
            log.error("Scheduled result reconciliation job failed", e);
        }
    }
}
