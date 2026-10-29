package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.placementdesk.placementdesk_backend.scheduling.dto.StudentScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/schedules")
@PreAuthorize("hasRole('STUDENT')")
@RequiredArgsConstructor
public class StudentScheduleController {

    private final SchedulingAllocationService allocationService;

    /**
     * T37: Returns published interview schedules for the authenticated student.
     * Unpublished draft allocations (is_published = false) are strictly excluded and invisible.
     */
    @GetMapping
    public ResponseEntity<List<StudentScheduleResponse>> getMyPublishedSchedules(Principal principal) {
        String studentEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.getPublishedSchedulesForStudent(studentEmail));
    }

    /**
     * T37: Returns published interview schedule for a specific application.
     */
    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<List<StudentScheduleResponse>> getPublishedScheduleForApplication(
        @PathVariable Long applicationId,
        Principal principal
    ) {
        String studentEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.getPublishedSchedulesForApplication(applicationId, studentEmail));
    }
}
