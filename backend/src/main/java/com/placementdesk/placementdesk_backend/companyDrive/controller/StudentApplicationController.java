package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentApplicationSummaryResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.WithdrawApplicationRequest;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveApplicationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/applications")
@PreAuthorize("hasRole('STUDENT')")
public class StudentApplicationController {

    private final DriveApplicationService driveApplicationService;

    public StudentApplicationController(DriveApplicationService driveApplicationService) {
        this.driveApplicationService = driveApplicationService;
    }

    @GetMapping
    public List<StudentApplicationSummaryResponse> getMyApplications(
        Authentication authentication,
        @RequestParam(required = false) Integer page,
        @RequestParam(required = false) Integer size
    ) {
        if (page != null || size != null) {
            int p = page != null ? Math.max(page, 0) : 0;
            int s = size != null ? Math.min(Math.max(size, 1), 100) : 50;
            return driveApplicationService.getStudentApplications(authentication.getName(), p, s);
        }
        return driveApplicationService.getStudentApplications(authentication.getName());
    }

    @GetMapping("/{applicationId}/timeline")
    public DriveApplicationTimelineResponse getApplicationTimeline(
        @PathVariable Long applicationId,
        Authentication authentication
    ) {
        return driveApplicationService.getStudentApplicationTimeline(
            applicationId,
            authentication.getName()
        );
    }

    @PostMapping("/{applicationId}/withdraw")
    public DriveApplicationResponse withdrawApplication(
        @PathVariable Long applicationId,
        @Valid @RequestBody(required = false) WithdrawApplicationRequest request,
        Authentication authentication
    ) {
        String reason = request != null ? request.reason() : null;
        return driveApplicationService.withdraw(
            applicationId,
            authentication.getName(),
            reason
        );
    }
}
