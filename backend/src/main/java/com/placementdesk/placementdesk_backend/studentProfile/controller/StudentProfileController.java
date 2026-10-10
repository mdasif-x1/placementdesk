package com.placementdesk.placementdesk_backend.studentProfile.controller;

import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileSaveRequest;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import jakarta.validation.Valid;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/profile")
public class StudentProfileController {

    private final StudentProfileService profileService;

    public StudentProfileController(StudentProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ProfileResponse getMyProfile(Authentication authentication) {
        requireStudent(authentication);
        return profileService.getMyProfile(authentication.getName());
    }

    @PutMapping("/draft")
    public ProfileResponse saveDraft(
        Authentication authentication,
        @Valid @RequestBody ProfileSaveRequest request
    ) {
        requireStudent(authentication);
        return profileService.saveDraft(authentication.getName(), request);
    }

    @PostMapping("/submit")
    public ProfileResponse submit(Authentication authentication) {
        requireStudent(authentication);
        return profileService.submit(authentication.getName());
    }

    private void requireStudent(Authentication authentication) {
        boolean isStudent = authentication != null
            && authentication.getAuthorities().stream()
            .anyMatch(authority ->
                "ROLE_STUDENT".equals(authority.getAuthority())
            );

        if (!isStudent) {
            throw new AccessDeniedException(
                "Only student accounts can access this profile"
            );
        }
    }
}
