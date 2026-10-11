package com.placementdesk.placementdesk_backend.studentResume.controller;

import com.placementdesk.placementdesk_backend.studentResume.dto.ResumeDownloadResponse;
import com.placementdesk.placementdesk_backend.studentResume.dto.StudentResumeResponse;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/student/resumes")
public class StudentResumeController {

    private final StudentResumeService resumeService;

    public StudentResumeController(StudentResumeService resumeService) {
        this.resumeService = resumeService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StudentResumeResponse upload(
        Authentication authentication,
        @RequestParam("file") MultipartFile file
    ) throws IOException {
        requireStudent(authentication);
        return resumeService.uploadResume(authentication.getName(), file);
    }

    @GetMapping
    public Page<StudentResumeResponse> getMyResumes(
        Authentication authentication,
        @PageableDefault(size = 20) Pageable pageable
    ) {
        requireStudent(authentication);
        return resumeService.getMyResumes(
            authentication.getName(),
            pageable
        );
    }

    @PutMapping("/{resumeVersionId}/active")
    public StudentResumeResponse selectActiveResume(
        Authentication authentication,
        @PathVariable @Positive Long resumeVersionId
    ) {
        requireStudent(authentication);
        return resumeService.selectActiveResume(
            authentication.getName(),
            resumeVersionId
        );
    }

    @GetMapping("/{resumeVersionId}/download")
    public ResumeDownloadResponse getDownloadUrl(
        Authentication authentication,
        @PathVariable @Positive Long resumeVersionId
    ) {
        requireStudent(authentication);

        String downloadUrl = resumeService.createMyResumeDownloadUrl(
            authentication.getName(),
            resumeVersionId
        );

        return new ResumeDownloadResponse(downloadUrl);
    }

    private void requireStudent(Authentication authentication) {
        boolean isStudent = authentication != null
            && authentication.getAuthorities().stream()
            .anyMatch(authority ->
                "ROLE_STUDENT".equals(authority.getAuthority())
            );

        if (!isStudent) {
            throw new AccessDeniedException(
                "Only student accounts can access student resumes"
            );
        }
    }
}
