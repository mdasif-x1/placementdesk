package com.placementdesk.placementdesk_backend.notification.controller;

import com.placementdesk.placementdesk_backend.notification.dto.FailedJobResponse;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tpo/jobs")
@PreAuthorize("hasRole('TPO')")
public class TpoJobAdminController {

    private final JobQueueRepository jobQueueRepository;

    public TpoJobAdminController(JobQueueRepository jobQueueRepository) {
        this.jobQueueRepository = jobQueueRepository;
    }

    @GetMapping("/failed")
    public Page<FailedJobResponse> getFailedJobs(
        @RequestParam(required = false) String jobType,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);

        Page<JobQueue> jobsPage;
        if (jobType != null && !jobType.isBlank()) {
            jobsPage = jobQueueRepository.findByStatusAndJobTypeOrderByCreatedAtDesc(
                "FAILED",
                jobType.trim().toUpperCase(),
                pageable
            );
        } else {
            jobsPage = jobQueueRepository.findByStatusOrderByCreatedAtDesc("FAILED", pageable);
        }

        return jobsPage.map(FailedJobResponse::fromEntity);
    }
}
