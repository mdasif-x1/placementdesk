package com.placementdesk.placementdesk_backend.academicVerification.controller;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionApprovalRequest;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionQueueItemResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionRejectionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionResponse;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicCorrectionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/academics/corrections")
public class TpoAcademicCorrectionController {

    private final AcademicCorrectionService correctionService;

    public TpoAcademicCorrectionController(
        AcademicCorrectionService correctionService
    ) {
        this.correctionService = correctionService;
    }

    @GetMapping("/pending")
    public Page<AcademicCorrectionQueueItemResponse> getPendingQueue(
        Authentication authentication,
        Pageable pageable
    ) {
        requireTpo(authentication);
        return correctionService.getPendingQueue(pageable);
    }

    @PostMapping("/{correctionRequestId}/approve")
    public AcademicCorrectionResponse approve(
        Authentication authentication,
        @PathVariable Long correctionRequestId,
        @Valid @RequestBody AcademicCorrectionApprovalRequest request
    ) {
        requireTpo(authentication);

        return correctionService.approve(
            correctionRequestId,
            request.expectedLockVersion(),
            authentication.getName()
        );
    }

    @PostMapping("/{correctionRequestId}/reject")
    public AcademicCorrectionResponse reject(
        Authentication authentication,
        @PathVariable Long correctionRequestId,
        @Valid @RequestBody AcademicCorrectionRejectionRequest request
    ) {
        requireTpo(authentication);

        return correctionService.reject(
            correctionRequestId,
            request.expectedLockVersion(),
            authentication.getName(),
            request.decisionReason()
        );
    }

    private void requireTpo(Authentication authentication) {
        boolean isTpo = authentication != null
            && authentication.getAuthorities().stream()
            .anyMatch(authority ->
                "ROLE_TPO".equals(authority.getAuthority())
            );

        if (!isTpo) {
            throw new AccessDeniedException(
                "Only TPO accounts can review academic correction requests"
            );
        }
    }
}
