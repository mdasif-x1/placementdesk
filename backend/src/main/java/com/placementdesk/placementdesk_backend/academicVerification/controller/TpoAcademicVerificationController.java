package com.placementdesk.placementdesk_backend.academicVerification.controller;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicApprovalRequest;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicRecordResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicRejectionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicReviewQueueItemResponse;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/academics")
public class TpoAcademicVerificationController {

    private final AcademicVerificationService academicService;

    public TpoAcademicVerificationController(
        AcademicVerificationService academicService
    ) {
        this.academicService = academicService;
    }

    @GetMapping("/pending")
    public Page<AcademicReviewQueueItemResponse> getPendingQueue(
        Pageable pageable
    ) {
        return academicService.getPendingQueue(pageable);
    }

    @PostMapping("/{recordId}/approve")
    public AcademicRecordResponse approve(
        @PathVariable Long recordId,
        Authentication authentication,
        @Valid @RequestBody AcademicApprovalRequest request
    ) {
        return academicService.approve(
            recordId,
            request.expectedSubmissionVersion(),
            authentication.getName()
        );
    }

    @PostMapping("/{recordId}/reject")
    public AcademicRecordResponse reject(
        @PathVariable Long recordId,
        Authentication authentication,
        @Valid @RequestBody AcademicRejectionRequest request
    ) {
        return academicService.reject(
            recordId,
            request.expectedSubmissionVersion(),
            authentication.getName(),
            request.reason()
        );
    }
}
