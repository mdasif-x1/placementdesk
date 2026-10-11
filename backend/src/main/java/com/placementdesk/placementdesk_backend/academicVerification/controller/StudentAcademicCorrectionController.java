package com.placementdesk.placementdesk_backend.academicVerification.controller;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionHistoryItemResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionSubmissionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicCorrectionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/academics/corrections")
public class StudentAcademicCorrectionController {

    private final AcademicCorrectionService correctionService;

    public StudentAcademicCorrectionController(
        AcademicCorrectionService correctionService
    ) {
        this.correctionService = correctionService;
    }

    @PostMapping
    public AcademicCorrectionResponse requestCorrection(
        Authentication authentication,
        @Valid @RequestBody AcademicCorrectionSubmissionRequest request
    ) {
        requireStudent(authentication);

        return correctionService.requestCorrection(
            authentication.getName(),
            request
        );
    }

    @GetMapping("/history")
    public Page<AcademicCorrectionHistoryItemResponse> getMyHistory(
        Authentication authentication,
        Pageable pageable
    ) {
        requireStudent(authentication);

        return correctionService.getMyHistory(
            authentication.getName(),
            pageable
        );
    }

    private void requireStudent(Authentication authentication) {
        boolean isStudent = authentication != null
            && authentication.getAuthorities().stream()
            .anyMatch(authority ->
                "ROLE_STUDENT".equals(authority.getAuthority())
            );

        if (!isStudent) {
            throw new AccessDeniedException(
                "Only student accounts can manage academic correction requests"
            );
        }
    }
}
