package com.placementdesk.placementdesk_backend.academicVerification.controller;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicRecordResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicSubmissionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/academics")
public class StudentAcademicController {

    private final AcademicVerificationService academicService;

    public StudentAcademicController(
        AcademicVerificationService academicService
    ) {
        this.academicService = academicService;
    }

    @GetMapping
    public ResponseEntity<AcademicRecordResponse> getMyRecord(
        Authentication authentication
    ) {
        requireStudent(authentication);

        return ResponseEntity.of(
            academicService.getMyRecord(authentication.getName())
        );
    }

    @PostMapping
    public AcademicRecordResponse submit(
        Authentication authentication,
        @Valid @RequestBody AcademicSubmissionRequest request
    ) {
        requireStudent(authentication);
        return academicService.submit(authentication.getName(), request);
    }

    private void requireStudent(Authentication authentication) {
        boolean isStudent = authentication != null
            && authentication.getAuthorities().stream()
            .anyMatch(authority ->
                "ROLE_STUDENT".equals(authority.getAuthority())
            );

        if (!isStudent) {
            throw new AccessDeniedException(
                "Only student accounts can access academic records"
            );
        }
    }
}
