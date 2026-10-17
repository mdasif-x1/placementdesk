
package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentDriveResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveApplicationService;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveEligibilityService;
import com.placementdesk.placementdesk_backend.companyDrive.service.StudentDriveListingService;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/drives")
@PreAuthorize("hasRole('STUDENT')")
public class DriveEligibilityController {

    private final DriveEligibilityService driveEligibilityService;
    private final StudentDriveListingService studentDriveListingService;
    private final DriveApplicationService driveApplicationService;

    public DriveEligibilityController(
        DriveEligibilityService driveEligibilityService,
        StudentDriveListingService studentDriveListingService,
        DriveApplicationService driveApplicationService
    ) {
        this.driveEligibilityService = driveEligibilityService;
        this.studentDriveListingService = studentDriveListingService;
        this.driveApplicationService = driveApplicationService;
    }

    @GetMapping
    public Page<StudentDriveResponse> getAvailableDrives(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String branch,
        @RequestParam(required = false) String batch,
        @RequestParam(required = false) String status,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size
    ) {
        return studentDriveListingService.findAvailableDrives(
            search,
            branch,
            batch,
            status,
            page,
            size
        );
    }

    @GetMapping("/{driveId}/eligibility")
    public DriveEligibilityResponse previewEligibility(
        @PathVariable Long driveId,
        Authentication authentication
    ) {
        return driveEligibilityService.evaluate(
            driveId,
            authentication.getName()
        );
    }

    @PostMapping("/{driveId}/applications")
    public DriveApplicationResponse applyToDrive(
        @PathVariable Long driveId,
        Authentication authentication
    ) {
        return driveApplicationService.apply(
            driveId,
            authentication.getName()
        );
    }
}
