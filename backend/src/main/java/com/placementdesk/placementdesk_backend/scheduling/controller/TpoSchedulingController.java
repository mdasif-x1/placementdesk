package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.placementdesk.placementdesk_backend.scheduling.dto.AddPanelMemberRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.AvailabilitySlotResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAvailabilitySlotRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreatePanelRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateRoomRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PanelMemberResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PanelResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.RoomResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateAvailabilitySlotRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdatePanelMemberRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdatePanelRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateRoomRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.GenerateProposalRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleProposalResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleQueueParticipantResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.RescheduleAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationHistoryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishedScheduleVersionResponse;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingResourceService;
import java.security.Principal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tpo/scheduling")
@PreAuthorize("hasRole('TPO')")
public class TpoSchedulingController {

    private final SchedulingResourceService schedulingService;
    private final com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService allocationService;

    public TpoSchedulingController(
        SchedulingResourceService schedulingService,
        com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService allocationService
    ) {
        this.schedulingService = schedulingService;
        this.allocationService = allocationService;
    }

    // =========================================================================
    // ROOMS
    // =========================================================================

    @PostMapping("/rooms")
    public ResponseEntity<RoomResponse> createRoom(@Valid @RequestBody CreateRoomRequest request) {
        RoomResponse response = schedulingService.createRoom(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/rooms")
    public ResponseEntity<List<RoomResponse>> getAllRooms(
        @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return ResponseEntity.ok(schedulingService.getAllRooms(activeOnly));
    }

    @GetMapping("/rooms/{id}")
    public ResponseEntity<RoomResponse> getRoom(@PathVariable Long id) {
        return ResponseEntity.ok(schedulingService.getRoom(id));
    }

    @PutMapping("/rooms/{id}")
    public ResponseEntity<RoomResponse> updateRoom(
        @PathVariable Long id,
        @Valid @RequestBody UpdateRoomRequest request
    ) {
        return ResponseEntity.ok(schedulingService.updateRoom(id, request));
    }

    @PatchMapping("/rooms/{id}/status")
    public ResponseEntity<RoomResponse> toggleRoomStatus(
        @PathVariable Long id,
        @RequestBody Map<String, Boolean> body
    ) {
        boolean active = body != null && Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(schedulingService.toggleRoomStatus(id, active));
    }

    // =========================================================================
    // PANELS
    // =========================================================================

    @PostMapping("/panels")
    public ResponseEntity<PanelResponse> createPanel(@Valid @RequestBody CreatePanelRequest request) {
        PanelResponse response = schedulingService.createPanel(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/panels")
    public ResponseEntity<List<PanelResponse>> getAllPanels(
        @RequestParam(required = false) Long driveId,
        @RequestParam(required = false) Long roundId,
        @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return ResponseEntity.ok(schedulingService.getAllPanels(driveId, roundId, activeOnly));
    }

    @GetMapping("/panels/{id}")
    public ResponseEntity<PanelResponse> getPanel(@PathVariable Long id) {
        return ResponseEntity.ok(schedulingService.getPanel(id));
    }

    @PutMapping("/panels/{id}")
    public ResponseEntity<PanelResponse> updatePanel(
        @PathVariable Long id,
        @Valid @RequestBody UpdatePanelRequest request
    ) {
        return ResponseEntity.ok(schedulingService.updatePanel(id, request));
    }

    @PatchMapping("/panels/{id}/status")
    public ResponseEntity<PanelResponse> togglePanelStatus(
        @PathVariable Long id,
        @RequestBody Map<String, Boolean> body
    ) {
        boolean active = body != null && Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(schedulingService.togglePanelStatus(id, active));
    }

    // =========================================================================
    // PANEL MEMBERS
    // =========================================================================

    @PostMapping("/panels/{panelId}/members")
    public ResponseEntity<PanelMemberResponse> addMemberToPanel(
        @PathVariable Long panelId,
        @Valid @RequestBody AddPanelMemberRequest request
    ) {
        PanelMemberResponse response = schedulingService.addMemberToPanel(panelId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/panels/{panelId}/members")
    public ResponseEntity<List<PanelMemberResponse>> getMembersForPanel(
        @PathVariable Long panelId,
        @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return ResponseEntity.ok(schedulingService.getMembersForPanel(panelId, activeOnly));
    }

    @PutMapping("/members/{memberId}")
    public ResponseEntity<PanelMemberResponse> updateMember(
        @PathVariable Long memberId,
        @Valid @RequestBody UpdatePanelMemberRequest request
    ) {
        return ResponseEntity.ok(schedulingService.updateMember(memberId, request));
    }

    @PatchMapping("/members/{memberId}/status")
    public ResponseEntity<PanelMemberResponse> toggleMemberStatus(
        @PathVariable Long memberId,
        @RequestBody Map<String, Boolean> body
    ) {
        boolean active = body != null && Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(schedulingService.toggleMemberStatus(memberId, active));
    }

    // =========================================================================
    // AVAILABILITY SLOTS
    // =========================================================================

    @PostMapping("/members/{memberId}/availability")
    public ResponseEntity<AvailabilitySlotResponse> addAvailabilitySlot(
        @PathVariable Long memberId,
        @Valid @RequestBody CreateAvailabilitySlotRequest request
    ) {
        AvailabilitySlotResponse response = schedulingService.addAvailabilitySlot(memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/members/{memberId}/availability")
    public ResponseEntity<List<AvailabilitySlotResponse>> getSlotsForMember(
        @PathVariable Long memberId,
        @RequestParam(defaultValue = "false") boolean activeOnly,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate
    ) {
        return ResponseEntity.ok(schedulingService.getSlotsForMember(memberId, activeOnly, startDate, endDate));
    }

    @PutMapping("/availability/{slotId}")
    public ResponseEntity<AvailabilitySlotResponse> updateAvailabilitySlot(
        @PathVariable Long slotId,
        @Valid @RequestBody UpdateAvailabilitySlotRequest request
    ) {
        return ResponseEntity.ok(schedulingService.updateAvailabilitySlot(slotId, request));
    }

    @PatchMapping("/availability/{slotId}/status")
    public ResponseEntity<AvailabilitySlotResponse> toggleAvailabilitySlotStatus(
        @PathVariable Long slotId,
        @RequestBody Map<String, Boolean> body
    ) {
        boolean active = body != null && Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(schedulingService.toggleAvailabilitySlotStatus(slotId, active));
    }

    // =========================================================================
    // ALLOCATIONS (T36)
    // =========================================================================

    @PostMapping("/allocations")
    public ResponseEntity<AllocationResponse> createAllocation(
        @Valid @RequestBody CreateAllocationRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        AllocationResponse response = allocationService.allocateInterviewWithRetry(request, tpoEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/allocations/check-conflict")
    public ResponseEntity<ConflictCheckResponse> checkConflict(
        @Valid @RequestBody ConflictCheckRequest request
    ) {
        ConflictCheckResponse response = allocationService.checkConflict(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/rounds/{roundId}/allocations")
    public ResponseEntity<List<AllocationResponse>> getAllocationsForRound(
        @PathVariable Long roundId
    ) {
        return ResponseEntity.ok(allocationService.getAllocationsForRound(roundId));
    }

    @GetMapping("/drives/{driveId}/allocations")
    public ResponseEntity<List<AllocationResponse>> getAllocationsForDrive(
        @PathVariable Long driveId
    ) {
        return ResponseEntity.ok(allocationService.getAllocationsForDrive(driveId));
    }

    @GetMapping("/allocations/{id}")
    public ResponseEntity<AllocationResponse> getAllocationById(
        @PathVariable Long id
    ) {
        return ResponseEntity.ok(allocationService.getAllocation(id));
    }

    @PutMapping("/allocations/{id}")
    public ResponseEntity<AllocationResponse> updateAllocation(
        @PathVariable Long id,
        @RequestBody UpdateAllocationRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.updateAllocation(id, request, tpoEmail));
    }

    @PostMapping("/allocations/{id}/cancel")
    public ResponseEntity<AllocationResponse> cancelAllocation(
        @PathVariable Long id,
        @RequestBody(required = false) Map<String, String> body,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(allocationService.cancelAllocation(id, reason, tpoEmail));
    }

    // =========================================================================
    // DAY 19: QUEUE & PROPOSALS (T37 + T38)
    // =========================================================================

    @GetMapping("/rounds/{roundId}/queue")
    public ResponseEntity<List<ScheduleQueueParticipantResponse>> getScheduleQueue(
        @PathVariable Long roundId
    ) {
        return ResponseEntity.ok(allocationService.getScheduleQueueForRound(roundId));
    }

    @PostMapping("/rounds/{roundId}/proposals/generate")
    public ResponseEntity<ScheduleProposalResponse> generateProposal(
        @PathVariable Long roundId,
        @Valid @RequestBody GenerateProposalRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.generateProposal(request, tpoEmail));
    }

    @GetMapping("/rounds/{roundId}/proposals")
    public ResponseEntity<List<AllocationResponse>> getProposalsForRound(
        @PathVariable Long roundId
    ) {
        return ResponseEntity.ok(allocationService.getProposalsForRound(roundId));
    }

    @PostMapping("/proposals/{allocationId}/accept")
    public ResponseEntity<AllocationResponse> acceptProposal(
        @PathVariable Long allocationId,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.acceptProposal(allocationId, tpoEmail));
    }

    @PostMapping("/proposals/{allocationId}/reject")
    public ResponseEntity<AllocationResponse> rejectProposal(
        @PathVariable Long allocationId,
        @RequestBody(required = false) Map<String, String> body,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(allocationService.rejectProposal(allocationId, reason, tpoEmail));
    }

    @PostMapping("/rounds/{roundId}/proposals/accept-all")
    public ResponseEntity<List<AllocationResponse>> acceptAllProposals(
        @PathVariable Long roundId,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.acceptAllProposals(roundId, tpoEmail));
    }

    @DeleteMapping("/rounds/{roundId}/proposals")
    public ResponseEntity<Map<String, String>> clearProposals(
        @PathVariable Long roundId
    ) {
        allocationService.clearProposalsForRound(roundId);
        return ResponseEntity.ok(Map.of("message", "All unaccepted proposals cleared successfully"));
    }

    // =========================================================================
    // DAY 20: PUBLICATION, RESCHEDULING & HISTORY (T39 + T40)
    // =========================================================================

    @PostMapping("/rounds/{roundId}/publish")
    public ResponseEntity<PublishScheduleResponse> publishSchedule(
        @PathVariable Long roundId,
        @RequestBody(required = false) PublishScheduleRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.publishSchedule(roundId, request, tpoEmail));
    }

    @PostMapping("/allocations/{id}/reschedule")
    public ResponseEntity<AllocationResponse> rescheduleAllocation(
        @PathVariable Long id,
        @Valid @RequestBody RescheduleAllocationRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(allocationService.rescheduleAllocation(id, request, tpoEmail));
    }

    @GetMapping("/allocations/{id}/history")
    public ResponseEntity<List<AllocationHistoryResponse>> getAllocationHistory(
        @PathVariable Long id
    ) {
        return ResponseEntity.ok(allocationService.getAllocationHistory(id));
    }

    @GetMapping("/rounds/{roundId}/versions")
    public ResponseEntity<List<PublishedScheduleVersionResponse>> getPublishedScheduleVersions(
        @PathVariable Long roundId
    ) {
        return ResponseEntity.ok(allocationService.getPublishedScheduleVersions(roundId));
    }
}
