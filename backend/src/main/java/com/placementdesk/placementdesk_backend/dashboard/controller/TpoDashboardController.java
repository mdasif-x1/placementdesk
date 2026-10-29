package com.placementdesk.placementdesk_backend.dashboard.controller;

import com.placementdesk.placementdesk_backend.dashboard.dto.TpoDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tpo/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasRole('TPO')")
public class TpoDashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<TpoDashboardSummaryResponse> getTpoDashboardSummary() {
        return ResponseEntity.ok(dashboardService.getTpoDashboardSummary());
    }
}
