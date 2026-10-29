package com.placementdesk.placementdesk_backend.dashboard.controller;

import com.placementdesk.placementdesk_backend.dashboard.dto.StudentDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/student/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasRole('STUDENT')")
public class StudentDashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<StudentDashboardSummaryResponse> getStudentDashboardSummary(Principal principal) {
        String studentEmail = principal != null ? principal.getName() : null;
        if (studentEmail == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(dashboardService.getStudentDashboardSummary(studentEmail));
    }
}
