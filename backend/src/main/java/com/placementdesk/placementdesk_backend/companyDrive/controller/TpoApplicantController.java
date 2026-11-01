package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.ApplicantReviewResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveApplicationService;
import com.placementdesk.placementdesk_backend.companyDrive.service.TpoApplicantManagementService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tpo")
@PreAuthorize("hasRole('TPO')")
public class TpoApplicantController {

    private final TpoApplicantManagementService applicantManagementService;
    private final DriveApplicationService driveApplicationService;

    public TpoApplicantController(
        TpoApplicantManagementService applicantManagementService,
        DriveApplicationService driveApplicationService
    ) {
        this.applicantManagementService = applicantManagementService;
        this.driveApplicationService = driveApplicationService;
    }

    @GetMapping("/drives/{driveId}/applicants")
    public Page<ApplicantReviewResponse> getDriveApplicants(
        @PathVariable Long driveId,
        @RequestParam(required = false) String branch,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String eligibilityReason,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return applicantManagementService.findApplicants(
            driveId,
            branch,
            status,
            search,
            eligibilityReason,
            page,
            size
        );
    }

    @GetMapping("/drives/{driveId}/applicants/export")
    public void exportApplicantsCsv(
        @PathVariable Long driveId,
        @RequestParam(required = false) String branch,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String eligibilityReason,
        HttpServletResponse response
    ) throws IOException {
        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"applicants-drive-" + driveId + ".csv\""
        );

        applicantManagementService.exportApplicantsCsv(
            driveId,
            branch,
            status,
            search,
            eligibilityReason,
            response.getWriter()
        );
    }

    @GetMapping("/applications/{applicationId}/timeline")
    public DriveApplicationTimelineResponse getApplicationAuditTimeline(
        @PathVariable Long applicationId
    ) {
        return driveApplicationService.getTpoApplicationTimeline(applicationId);
    }
}
