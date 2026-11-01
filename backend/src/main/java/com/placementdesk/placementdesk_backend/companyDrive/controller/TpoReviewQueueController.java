package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.ResolveReviewItemRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ReviewWorkItemResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
import com.placementdesk.placementdesk_backend.companyDrive.service.ResultReconciliationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tpo/drives/{driveId}/review-queue")
@PreAuthorize("hasRole('TPO')")
public class TpoReviewQueueController {

    private final DriveRoundService driveRoundService;
    private final ResultReconciliationService reconciliationService;

    public TpoReviewQueueController(
        DriveRoundService driveRoundService,
        ResultReconciliationService reconciliationService
    ) {
        this.driveRoundService = driveRoundService;
        this.reconciliationService = reconciliationService;
    }

    @GetMapping
    public ResponseEntity<List<ReviewWorkItemResponse>> getReviewQueue(@PathVariable Long driveId) {
        List<ReviewWorkItemResponse> queue = driveRoundService.getReviewWorkQueue(driveId);
        return ResponseEntity.ok(queue);
    }

    @PostMapping("/{itemId}/resolve")
    public ResponseEntity<ReviewWorkItemResponse> resolveItem(
        @PathVariable Long driveId,
        @PathVariable Long itemId,
        @Valid @RequestBody ResolveReviewItemRequest request,
        Authentication authentication
    ) {
        ReviewWorkItemResponse response = driveRoundService.resolveReviewItem(
            itemId,
            request,
            authentication.getName()
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/reconcile")
    public ResponseEntity<ResultReconciliationService.ReconciliationReport> triggerReconciliation(
        @PathVariable Long driveId
    ) {
        var report = reconciliationService.reconcileDrive(driveId);
        return ResponseEntity.ok(report);
    }
}
