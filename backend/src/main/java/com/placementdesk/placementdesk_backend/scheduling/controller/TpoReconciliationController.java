package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationIssueResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationSummaryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ResolveIssueRequest;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingReconciliationService;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller for TPO scheduling reliability and failed-work review (T44).
 */
@RestController
@RequestMapping("/api/tpo/scheduling/reconciliation")
@PreAuthorize("hasRole('TPO')")
@RequiredArgsConstructor
public class TpoReconciliationController {

    private final SchedulingReconciliationService reconciliationService;

    @PostMapping("/run")
    public ResponseEntity<ReconciliationSummaryResponse> runReconciliation(
        @RequestParam(defaultValue = "90") int staleThresholdMinutes
    ) {
        ReconciliationSummaryResponse response = reconciliationService.runReconciliation(staleThresholdMinutes);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/issues")
    public ResponseEntity<Page<ReconciliationIssueResponse>> getIssues(
        @RequestParam(required = false, defaultValue = "ALL") String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        int boundedPage = Math.max(page, 0);
        int boundedSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize);
        return ResponseEntity.ok(reconciliationService.getIssues(status, pageable));
    }

    @PostMapping("/issues/{id}/resolve")
    public ResponseEntity<ReconciliationIssueResponse> resolveIssue(
        @PathVariable Long id,
        @Valid @RequestBody ResolveIssueRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : "TPO";
        ReconciliationIssueResponse response = reconciliationService.resolveIssue(id, request, tpoEmail);
        return ResponseEntity.ok(response);
    }
}
