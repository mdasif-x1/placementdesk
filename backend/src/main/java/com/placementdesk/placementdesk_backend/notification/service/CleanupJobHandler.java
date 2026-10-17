package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Placeholder cleanup handler as required by Day 12 T23 build steps.
 * Explicitly performs zero destructive deletions unless a specific cleanup rule is authorized.
 */
@Component
public class CleanupJobHandler implements JobHandler {

    private static final Logger log = LoggerFactory.getLogger(CleanupJobHandler.class);

    @Override
    public String getJobType() {
        return "CLEANUP";
    }

    @Override
    public void handle(JobQueue job) throws Exception {
        log.info("Executing cleanup placeholder job {}. No destructive deletion performed.", job.getId());
    }
}
