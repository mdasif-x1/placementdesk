package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CreateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundParticipantResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundPreviewResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tpo/drives/{driveId}/rounds")
@PreAuthorize("hasRole('TPO')")
public class TpoDriveRoundController {

    private final DriveRoundService driveRoundService;

    public TpoDriveRoundController(DriveRoundService driveRoundService) {
        this.driveRoundService = driveRoundService;
    }

    @GetMapping
    public List<DriveRoundResponse> getRounds(@PathVariable Long driveId) {
        return driveRoundService.getRoundsForDrive(driveId);
    }

    @PostMapping
    public ResponseEntity<DriveRoundResponse> createRound(
        @PathVariable Long driveId,
        @Valid @RequestBody CreateRoundRequest request,
        Authentication authentication
    ) {
        DriveRoundResponse response = driveRoundService.createRound(
            driveId,
            request,
            authentication.getName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{roundId}")
    public ResponseEntity<DriveRoundResponse> updateRound(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @Valid @RequestBody UpdateRoundRequest request,
        Authentication authentication
    ) {
        DriveRoundResponse response = driveRoundService.updateRound(
            driveId,
            roundId,
            request,
            authentication.getName()
        );
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{roundId}")
    public ResponseEntity<Void> deleteRound(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        Authentication authentication
    ) {
        driveRoundService.deleteRound(driveId, roundId, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{roundId}/participants")
    public List<RoundParticipantResponse> getParticipants(
        @PathVariable Long driveId,
        @PathVariable Long roundId
    ) {
        return driveRoundService.getParticipantsForRound(driveId, roundId);
    }

    @PostMapping("/{roundId}/results")
    public ResponseEntity<Map<String, String>> recordResults(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @Valid @RequestBody List<RecordRoundResultRequest> results,
        Authentication authentication
    ) {
        driveRoundService.recordResults(driveId, roundId, results, authentication.getName());
        return ResponseEntity.ok(Map.of("message", "Round results recorded successfully"));
    }

    @GetMapping("/{roundId}/preview")
    public ResponseEntity<RoundPreviewResponse> getRoundPreview(
        @PathVariable Long driveId,
        @PathVariable Long roundId
    ) {
        RoundPreviewResponse preview = driveRoundService.getRoundPreview(driveId, roundId);
        return ResponseEntity.ok(preview);
    }

    @PostMapping("/{roundId}/publish")
    public ResponseEntity<DriveRoundResponse> publishResults(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        Authentication authentication
    ) {
        DriveRoundResponse response = driveRoundService.publishRoundResults(
            driveId,
            roundId,
            authentication.getName()
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{roundId}/results/{resultId}/correct")
    public ResponseEntity<com.placementdesk.placementdesk_backend.companyDrive.dto.ResultCorrectionResponse> correctResult(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @PathVariable Long resultId,
        @Valid @RequestBody com.placementdesk.placementdesk_backend.companyDrive.dto.CorrectRoundResultRequest request,
        Authentication authentication
    ) {
        var response = driveRoundService.correctResult(
            driveId,
            roundId,
            resultId,
            request,
            authentication.getName()
        );
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{roundId}/results/{resultId}/corrections")
    public ResponseEntity<List<com.placementdesk.placementdesk_backend.companyDrive.dto.ResultCorrectionResponse>> getCorrections(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @PathVariable Long resultId
    ) {
        var responses = driveRoundService.getCorrectionsForResult(
            driveId,
            roundId,
            resultId
        );
        return ResponseEntity.ok(responses);
    }
}
