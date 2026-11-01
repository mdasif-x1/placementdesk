
package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CompleteDriveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveCompletionReadinessResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDeadlineExtensionRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleAuditResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveCompletionReconciliationService;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveLifecycleService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tpo/drives")
@PreAuthorize("hasRole('TPO')")
public class TpoDriveLifecycleController {

    private final DriveLifecycleService driveLifecycleService;
    private final DriveCompletionReconciliationService reconciliationService;

    public TpoDriveLifecycleController(
        DriveLifecycleService driveLifecycleService,
        DriveCompletionReconciliationService reconciliationService
    ) {
        this.driveLifecycleService = driveLifecycleService;
        this.reconciliationService = reconciliationService;
    }

    @GetMapping
    public Page<DriveDraftResponse> listLifecycleDrives(
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        validatePagination(page, size);

        Pageable pageable = PageRequest.of(page, size);

        return driveLifecycleService.listLifecycleDrives(
            status,
            search,
            pageable
        );
    }

    @GetMapping("/{driveId}/history")
    public List<DriveLifecycleAuditResponse> getDriveHistory(
        @PathVariable Long driveId
    ) {
        return driveLifecycleService.getDriveHistory(driveId);
    }

    @PostMapping("/{driveId}/publish")
    public DriveLifecycleResponse publishDrive(
        @PathVariable Long driveId,
        Authentication authentication
    ) {
        return driveLifecycleService.publishDrive(
            driveId,
            authentication.getName()
        );
    }

    @PostMapping("/{driveId}/close")
    public DriveLifecycleResponse closeDrive(
        @PathVariable Long driveId,
        @Valid @RequestBody DriveLifecycleRequest request,
        Authentication authentication
    ) {
        return driveLifecycleService.closeDrive(
            driveId,
            request,
            authentication.getName()
        );
    }

    @PostMapping("/{driveId}/cancel")
    public DriveLifecycleResponse cancelDrive(
        @PathVariable Long driveId,
        @Valid @RequestBody DriveLifecycleRequest request,
        Authentication authentication
    ) {
        return driveLifecycleService.cancelDrive(
            driveId,
            request,
            authentication.getName()
        );
    }

    @PostMapping("/{driveId}/start")
    public DriveLifecycleResponse startDrive(
        @PathVariable Long driveId,
        Authentication authentication
    ) {
        return driveLifecycleService.startDrive(
            driveId,
            authentication.getName()
        );
    }

    @GetMapping("/{driveId}/completion-readiness")
    public DriveCompletionReadinessResponse getCompletionReadiness(
        @PathVariable Long driveId
    ) {
        return reconciliationService.checkReadiness(driveId);
    }

    @PostMapping("/{driveId}/complete")
    public DriveCompletionReadinessResponse completeDrive(
        @PathVariable Long driveId,
        @Valid @RequestBody(required = false) CompleteDriveRequest request,
        Authentication authentication
    ) {
        return reconciliationService.completeDrive(
            driveId,
            request,
            authentication.getName()
        );
    }

    @PostMapping("/{driveId}/extend-deadline")
    public DriveLifecycleResponse extendDeadline(
        @PathVariable Long driveId,
        @Valid @RequestBody DriveDeadlineExtensionRequest request,
        Authentication authentication
    ) {
        return driveLifecycleService.extendDeadline(
            driveId,
            request,
            authentication.getName()
        );
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                "Page must be non-negative and size must be between 1 and 100"
            );
        }
    }
}
