package com.placementdesk.placementdesk_backend.notification.controller;

import com.placementdesk.placementdesk_backend.notification.dto.FailedJobResponse;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TpoJobAdminControllerTest {

    @Mock
    private JobQueueRepository jobQueueRepository;

    @InjectMocks
    private TpoJobAdminController controller;

    @Test
    @DisplayName("TpoJobAdminController class should have @PreAuthorize hasRole('TPO') annotation")
    void controllerShouldHaveTpoPreAuthorizeAnnotation() {
        PreAuthorize annotation = TpoJobAdminController.class.getAnnotation(PreAuthorize.class);
        assertNotNull(annotation);
        assertEquals("hasRole('TPO')", annotation.value());
    }

    @Test
    @DisplayName("getFailedJobs should return paginated failed jobs mapped to FailedJobResponse without sensitive payload")
    void getFailedJobsShouldReturnPaginatedFailedJobs() {
        JobQueue failedJob = new JobQueue("EMAIL", "{\"sensitive\":\"token_123\"}", Instant.now());
        failedJob.setId(99L);
        failedJob.setStatus("FAILED");
        failedJob.setLastError("SMTP timeout error");
        failedJob.setAttempts(5);

        Page<JobQueue> page = new PageImpl<>(List.of(failedJob), PageRequest.of(0, 20), 1);
        when(jobQueueRepository.findByStatusOrderByCreatedAtDesc(eq("FAILED"), any(Pageable.class)))
            .thenReturn(page);

        Page<FailedJobResponse> response = controller.getFailedJobs(null, 0, 20);

        assertEquals(1, response.getTotalElements());
        FailedJobResponse item = response.getContent().get(0);
        assertEquals(99L, item.id());
        assertEquals("EMAIL", item.jobType());
        assertEquals(5, item.attempts());
        assertEquals("SMTP timeout error", item.lastError());
    }

    @Test
    @DisplayName("getFailedJobs with jobType filter should query by status and jobType")
    void getFailedJobsWithJobTypeShouldQueryFiltered() {
        JobQueue failedJob = new JobQueue("REMINDER", "{}", Instant.now());
        failedJob.setId(105L);
        failedJob.setStatus("FAILED");
        failedJob.setAttempts(5);

        Page<JobQueue> page = new PageImpl<>(List.of(failedJob), PageRequest.of(0, 20), 1);
        when(jobQueueRepository.findByStatusAndJobTypeOrderByCreatedAtDesc(eq("FAILED"), eq("REMINDER"), any(Pageable.class)))
            .thenReturn(page);

        Page<FailedJobResponse> response = controller.getFailedJobs("reminder", 0, 20);

        assertEquals(1, response.getTotalElements());
        verify(jobQueueRepository).findByStatusAndJobTypeOrderByCreatedAtDesc(eq("FAILED"), eq("REMINDER"), any(Pageable.class));
    }
}
