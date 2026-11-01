package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.scheduling.controller.TpoReconciliationController;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationIssueResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationSummaryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ResolveIssueRequest;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("T44: TPO Failed-Work Queue Controller Tests")
class FailedWorkQueueTest {

    @Mock
    private SchedulingReconciliationService reconciliationService;

    @Mock
    private Principal principal;

    private TpoReconciliationController controller;

    @BeforeEach
    void setUp() {
        controller = new TpoReconciliationController(reconciliationService);
    }

    @Test
    @DisplayName("TPO can trigger manual reconciliation run")
    void testTpoCanRunReconciliation() {
        when(reconciliationService.runReconciliation(90))
            .thenReturn(new ReconciliationSummaryResponse(2L, 5L, 1, LocalDateTime.now()));

        ResponseEntity<ReconciliationSummaryResponse> response = controller.runReconciliation(90);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2L, response.getBody().openCount());
        assertEquals(1, response.getBody().newlyDetectedCount());
    }

    @Test
    @DisplayName("TPO can retrieve failed-work queue with pagination and status filter")
    void testTpoCanGetIssues() {
        ReconciliationIssueResponse issue = new ReconciliationIssueResponse(
            1L,
            "STALE_IN_PROGRESS_SESSION",
            10L,
            20L,
            30L,
            40L,
            50L,
            "CRITICAL",
            "OPEN",
            "Stale session detected",
            null,
            null,
            null,
            null,
            "corr-123",
            LocalDateTime.now(),
            LocalDateTime.now()
        );

        Page<ReconciliationIssueResponse> page = new PageImpl<>(List.of(issue), PageRequest.of(0, 20), 1);
        when(reconciliationService.getIssues(eq("OPEN"), any())).thenReturn(page);

        ResponseEntity<Page<ReconciliationIssueResponse>> response = controller.getIssues("OPEN", 0, 20);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getTotalElements());
        assertEquals("STALE_IN_PROGRESS_SESSION", response.getBody().getContent().get(0).issueType());
    }

    @Test
    @DisplayName("TPO can resolve failed-work issue with audited action and notes")
    void testTpoCanResolveIssue() {
        when(principal.getName()).thenReturn("head_tpo@kit.ac.in");

        ReconciliationIssueResponse resolved = new ReconciliationIssueResponse(
            1L,
            "STALE_IN_PROGRESS_SESSION",
            10L,
            20L,
            30L,
            40L,
            50L,
            "CRITICAL",
            "RESOLVED",
            "Stale session detected",
            "FORCE_COMPLETE_SESSION",
            "Candidate verified completed",
            "head_tpo@kit.ac.in",
            LocalDateTime.now(),
            "corr-456",
            LocalDateTime.now(),
            LocalDateTime.now()
        );

        ResolveIssueRequest request = new ResolveIssueRequest(
            "FORCE_COMPLETE_SESSION",
            "Candidate verified completed"
        );

        when(reconciliationService.resolveIssue(eq(1L), eq(request), eq("head_tpo@kit.ac.in")))
            .thenReturn(resolved);

        ResponseEntity<ReconciliationIssueResponse> response = controller.resolveIssue(1L, request, principal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("RESOLVED", response.getBody().status());
        assertEquals("head_tpo@kit.ac.in", response.getBody().resolvedBy());
        assertEquals("FORCE_COMPLETE_SESSION", response.getBody().resolutionAction());
    }
}
