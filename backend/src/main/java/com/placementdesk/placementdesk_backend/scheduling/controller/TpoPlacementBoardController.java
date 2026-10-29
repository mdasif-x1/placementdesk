package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.placementdesk.placementdesk_backend.scheduling.dto.InterviewSessionResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PlacementBoardResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateSessionStateRequest;
import com.placementdesk.placementdesk_backend.scheduling.service.LiveEventBroadcasterService;
import com.placementdesk.placementdesk_backend.scheduling.service.PlacementDayBoardService;
import jakarta.validation.Valid;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Controller exposing Placement-Day Operations Board endpoints for TPOs (T42, T43).
 * Strictly decoupled from academic round results.
 */
@RestController
@RequestMapping("/api/tpo/placement-day")
@PreAuthorize("hasRole('TPO')")
@RequiredArgsConstructor
public class TpoPlacementBoardController {

    private final PlacementDayBoardService boardService;
    private final LiveEventBroadcasterService broadcasterService;

    /**
     * Subscribes to Server-Sent Events (SSE) for live placement-day board updates (T43).
     */
    @GetMapping(value = "/rounds/{roundId}/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribeBoardEvents(@PathVariable Long roundId, Principal principal) {
        String tpoEmail = principal != null ? principal.getName() : "TPO";
        return broadcasterService.subscribeBoard(roundId, tpoEmail);
    }

    /**
     * Retrieves the placement-day board state and statistics for a drive round.
     * Synchronizes any newly published allocations into sessions.
     */
    @GetMapping("/rounds/{roundId}/board")
    public ResponseEntity<PlacementBoardResponse> getBoard(
        @PathVariable Long roundId,
        @RequestParam(required = false) Long panelId,
        @RequestParam(required = false) Long roomId
    ) {
        return ResponseEntity.ok(boardService.getBoard(roundId, panelId, roomId));
    }

    /**
     * Executes a state transition on an interview session.
     */
    @PostMapping("/sessions/{id}/transition")
    public ResponseEntity<InterviewSessionResponse> transitionSession(
        @PathVariable Long id,
        @Valid @RequestBody UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, request.action(), request.notes(), tpoEmail));
    }

    /**
     * Shortcut: Check in student for their interview session.
     */
    @PostMapping("/sessions/{id}/check-in")
    public ResponseEntity<InterviewSessionResponse> checkIn(
        @PathVariable Long id,
        @RequestBody(required = false) UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, "CHECK_IN", notes, tpoEmail));
    }

    /**
     * Shortcut: Call candidate / move to waiting area.
     */
    @PostMapping("/sessions/{id}/wait")
    public ResponseEntity<InterviewSessionResponse> waitCandidate(
        @PathVariable Long id,
        @RequestBody(required = false) UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, "WAIT", notes, tpoEmail));
    }

    /**
     * Shortcut: Start interview.
     */
    @PostMapping("/sessions/{id}/start")
    public ResponseEntity<InterviewSessionResponse> startInterview(
        @PathVariable Long id,
        @RequestBody(required = false) UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, "START", notes, tpoEmail));
    }

    /**
     * Shortcut: Complete interview.
     */
    @PostMapping("/sessions/{id}/complete")
    public ResponseEntity<InterviewSessionResponse> completeInterview(
        @PathVariable Long id,
        @RequestBody(required = false) UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, "COMPLETE", notes, tpoEmail));
    }

    /**
     * Shortcut: Mark candidate absent.
     */
    @PostMapping("/sessions/{id}/mark-absent")
    public ResponseEntity<InterviewSessionResponse> markAbsent(
        @PathVariable Long id,
        @RequestBody(required = false) UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, "MARK_ABSENT", notes, tpoEmail));
    }

    /**
     * Shortcut: Re-check in an absent candidate (TPO override).
     */
    @PostMapping("/sessions/{id}/re-check-in")
    public ResponseEntity<InterviewSessionResponse> reCheckIn(
        @PathVariable Long id,
        @RequestBody(required = false) UpdateSessionStateRequest request,
        Principal principal
    ) {
        String tpoEmail = principal != null ? principal.getName() : null;
        String notes = request != null ? request.notes() : null;
        return ResponseEntity.ok(boardService.transitionSession(id, "RE_CHECK_IN", notes, tpoEmail));
    }

    /**
     * Retrieves session details by ID.
     */
    @GetMapping("/sessions/{id}")
    public ResponseEntity<InterviewSessionResponse> getSessionDetails(@PathVariable Long id) {
        return ResponseEntity.ok(boardService.getSessionDetails(id));
    }
}
