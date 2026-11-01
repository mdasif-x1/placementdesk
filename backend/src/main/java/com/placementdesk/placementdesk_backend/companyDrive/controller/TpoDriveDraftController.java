package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftSaveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveDraftService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tpo/drive-drafts")
@PreAuthorize("hasRole('TPO')")
public class TpoDriveDraftController {

    private final DriveDraftService driveDraftService;

    public TpoDriveDraftController(DriveDraftService driveDraftService) {
        this.driveDraftService = driveDraftService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DriveDraftResponse createDraft(
        @Valid @RequestBody DriveDraftSaveRequest request
    ) {
        return driveDraftService.createDraft(request);
    }

    @GetMapping
    public Page<DriveDraftResponse> listDrafts(
        @RequestParam(required = false) Long companyId,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException(
                "Page must be non-negative and size must be between 1 and 100"
            );
        }

        Pageable pageable = PageRequest.of(page, size);

        return driveDraftService.listDrafts(
            companyId,
            search,
            pageable
        );
    }

    @GetMapping("/{draftId}")
    public DriveDraftResponse getDraft(
        @PathVariable Long draftId
    ) {
        return driveDraftService.getDraft(draftId);
    }

    @PutMapping("/{draftId}")
    public DriveDraftResponse updateDraft(
        @PathVariable Long draftId,
        @Valid @RequestBody DriveDraftSaveRequest request
    ) {
        return driveDraftService.updateDraft(draftId, request);
    }
}
