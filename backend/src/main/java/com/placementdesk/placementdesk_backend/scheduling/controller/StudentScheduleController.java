package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationHistoryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleAcknowledgementResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.StudentScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.service.CalendarIcsService;
import com.placementdesk.placementdesk_backend.scheduling.service.LiveEventBroadcasterService;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Principal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/student/schedules")
@PreAuthorize("hasRole('STUDENT')")
@RequiredArgsConstructor
public class StudentScheduleController {

    private final SchedulingAllocationService allocationService;
    private final CalendarIcsService calendarIcsService;
    private final LiveEventBroadcasterService broadcasterService;
    private final UserRepository userRepository;

    /**
     * T43: Subscribes student to Server-Sent Events (SSE) for real-time interview slot and notification updates.
     */
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeStudentEvents(Principal principal) {
        String studentEmail = principal != null ? principal.getName() : null;
        User student = userRepository.findByEmail(studentEmail)
            .orElseThrow(() -> new IllegalArgumentException("Student not found"));
        return broadcasterService.subscribeStudent(student.getId(), studentEmail);
    }

    /**
     * T37: Returns published interview schedules for the authenticated student.
     * Unpublished draft allocations (is_published = false) are strictly excluded and invisible.
     */
    @GetMapping
    public ResponseEntity<List<StudentScheduleResponse>> getMyPublishedSchedules(
        Principal principal,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        String studentEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.getPublishedSchedulesForStudent(studentEmail, page, size));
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

    /**
     * T39: Acknowledge receipt and confirmation of current published schedule version.
     */
    @PostMapping("/{allocationId}/acknowledge")
    public ResponseEntity<ScheduleAcknowledgementResponse> acknowledgeSchedule(
        @PathVariable Long allocationId,
        HttpServletRequest httpRequest,
        Principal principal
    ) {
        String studentEmail = principal != null ? principal.getName() : null;
        String ip = httpRequest != null ? httpRequest.getRemoteAddr() : null;
        String userAgent = httpRequest != null ? httpRequest.getHeader("User-Agent") : null;
        return ResponseEntity.ok(allocationService.acknowledgeSchedule(allocationId, studentEmail, ip, userAgent));
    }

    /**
     * T40: Student history timeline view for their interview slot.
     */
    @GetMapping("/{allocationId}/history")
    public ResponseEntity<List<AllocationHistoryResponse>> getMyScheduleHistory(
        @PathVariable Long allocationId,
        Principal principal
    ) {
        String studentEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.getAllocationHistoryForStudent(allocationId, studentEmail));
    }

    /**
     * T41: Download RFC 5545 iCalendar (.ics) file for a specific interview allocation.
     * Enforces student ownership and published state.
     */
    @GetMapping(value = "/{allocationId}/calendar.ics", produces = "text/calendar")
    public ResponseEntity<String> getScheduleCalendarIcs(
        @PathVariable Long allocationId,
        Principal principal
    ) {
        String studentEmail = principal != null ? principal.getName() : null;
        InterviewAllocation alloc = allocationService.getPublishedAllocationForStudent(allocationId, studentEmail);
        String icsContent = calendarIcsService.generateIcsForAllocation(alloc);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment()
            .filename("interview-" + allocationId + ".ics")
            .build());

        return new ResponseEntity<>(icsContent, headers, HttpStatus.OK);
    }

    /**
     * T41: Download RFC 5545 iCalendar (.ics) feed containing all upcoming published interviews for the student.
     */
    @GetMapping(value = "/calendar.ics", produces = "text/calendar")
    public ResponseEntity<String> getAllSchedulesCalendarIcs(
        Principal principal
    ) {
        String studentEmail = principal != null ? principal.getName() : null;
        List<InterviewAllocation> allocations = allocationService.getPublishedAllocationEntitiesForStudent(studentEmail);
        String icsContent = calendarIcsService.generateIcsForAllocations(allocations);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"));
        headers.setContentDisposition(ContentDisposition.attachment()
            .filename("placement-interviews.ics")
            .build());

        return new ResponseEntity<>(icsContent, headers, HttpStatus.OK);
    }
}
