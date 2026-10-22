package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingBatchResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.PublishStagedResultsRequest;
import com.placementdesk.placementdesk_backend.companyDrive.service.CsvResultStagingService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/tpo/drives/{driveId}/rounds/{roundId}/results/csv")
@PreAuthorize("hasRole('TPO')")
public class TpoCsvResultController {

    private final CsvResultStagingService csvResultStagingService;

    public TpoCsvResultController(CsvResultStagingService csvResultStagingService) {
        this.csvResultStagingService = csvResultStagingService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvStagingBatchResponse> uploadCsv(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @RequestParam("file") MultipartFile file,
        Authentication authentication
    ) {
        CsvStagingBatchResponse response = csvResultStagingService.uploadAndStageCsv(
            driveId,
            roundId,
            file,
            authentication.getName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/template")
    public void downloadTemplate(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        HttpServletResponse response
    ) throws IOException {
        String csvContent = csvResultStagingService.generateCsvTemplate(driveId, roundId);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"round-" + roundId + "-results-template.csv\""
        );
        response.getWriter().write(csvContent);
        response.getWriter().flush();
    }

    @GetMapping("/batches/{batchId}")
    public ResponseEntity<CsvStagingBatchResponse> getBatch(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @PathVariable Long batchId
    ) {
        CsvStagingBatchResponse response = csvResultStagingService.getStagingBatch(driveId, roundId, batchId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/batches")
    public ResponseEntity<List<CsvStagingBatchResponse>> listBatches(
        @PathVariable Long driveId,
        @PathVariable Long roundId
    ) {
        List<CsvStagingBatchResponse> responses = csvResultStagingService.getStagingBatchesForRound(driveId, roundId);
        return ResponseEntity.ok(responses);
    }

    /**
     * T31: Download error report CSV for a staging batch.
     * Returns only invalid rows with stable 1-based source row numbers and formula-sanitized values.
     */
    @GetMapping("/batches/{batchId}/errors/csv")
    public void downloadErrorReport(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @PathVariable Long batchId,
        HttpServletResponse response
    ) throws IOException {
        String csvContent = csvResultStagingService.exportErrorRowsCsv(driveId, roundId, batchId);

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"batch-" + batchId + "-errors.csv\""
        );
        response.getWriter().write(csvContent);
        response.getWriter().flush();
    }

    /**
     * T32: Publish a validated READY staging batch as final round results.
     * Requires batch and optional round concurrency version tokens.
     * Atomic: writes DriveRoundResult rows, updates application statuses, enqueues notifications.
     */
    @PostMapping("/batches/{batchId}/publish")
    public ResponseEntity<CsvStagingBatchResponse> publishBatch(
        @PathVariable Long driveId,
        @PathVariable Long roundId,
        @PathVariable Long batchId,
        @Valid @RequestBody PublishStagedResultsRequest request,
        Authentication authentication
    ) {
        CsvStagingBatchResponse response = csvResultStagingService.publishStagedResults(
            driveId,
            roundId,
            batchId,
            request,
            authentication.getName()
        );
        return ResponseEntity.ok(response);
    }
}
