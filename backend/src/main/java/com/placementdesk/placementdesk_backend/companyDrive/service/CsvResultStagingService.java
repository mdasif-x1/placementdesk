package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingBatchResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingRowResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.PublishStagedResultsRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingBatch;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingRow;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CsvResultStagingBatchRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CsvResultStagingRowRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.service.JobQueueService;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class CsvResultStagingService {

    public static final Set<String> ALLOWED_CSV_STATUSES = Set.of(
        "QUALIFIED", "REJECTED", "ON_HOLD", "ATTENDED", "ABSENT"
    );

    private static final String COL_APP_ID = "application_id";
    private static final String COL_ROLL = "student_roll";
    private static final String COL_STATUS = "status";
    private static final String COL_NOTE = "note";

    private final DriveRoundRepository driveRoundRepository;
    private final DriveRoundResultRepository driveRoundResultRepository;
    private final DriveApplicationRepository driveApplicationRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final UserRepository userRepository;
    private final CsvResultStagingBatchRepository stagingBatchRepository;
    private final CsvResultStagingRowRepository stagingRowRepository;
    private final DriveRoundAuditLogRepository driveRoundAuditLogRepository;
    private final DriveApplicationAuditLogRepository driveApplicationAuditLogRepository;
    private final JobQueueService jobQueueService;

    public CsvResultStagingService(
        DriveRoundRepository driveRoundRepository,
        DriveRoundResultRepository driveRoundResultRepository,
        DriveApplicationRepository driveApplicationRepository,
        StudentProfileRepository studentProfileRepository,
        UserRepository userRepository,
        CsvResultStagingBatchRepository stagingBatchRepository,
        CsvResultStagingRowRepository stagingRowRepository,
        DriveRoundAuditLogRepository driveRoundAuditLogRepository,
        DriveApplicationAuditLogRepository driveApplicationAuditLogRepository,
        JobQueueService jobQueueService
    ) {
        this.driveRoundRepository = driveRoundRepository;
        this.driveRoundResultRepository = driveRoundResultRepository;
        this.driveApplicationRepository = driveApplicationRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.userRepository = userRepository;
        this.stagingBatchRepository = stagingBatchRepository;
        this.stagingRowRepository = stagingRowRepository;
        this.driveRoundAuditLogRepository = driveRoundAuditLogRepository;
        this.driveApplicationAuditLogRepository = driveApplicationAuditLogRepository;
        this.jobQueueService = jobQueueService;
    }

    public CsvStagingBatchResponse uploadAndStageCsv(
        Long driveId,
        Long roundId,
        MultipartFile file,
        String tpoEmail
    ) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file must not be empty");
        }

        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (round.isResultsPublished()) {
            throw new IllegalStateException("Cannot stage results for a round that has already been published");
        }

        User uploader = userRepository.findByEmail(tpoEmail)
            .orElseThrow(() -> new IllegalArgumentException("Uploader account not found"));

        // If Round N > 1, retrieve previous round for qualification checks
        DriveRound previousRound = null;
        if (round.getRoundSequence() > 1) {
            previousRound = driveRoundRepository
                .findByDrive_IdAndRoundSequence(driveId, round.getRoundSequence() - 1)
                .orElse(null);
        }

        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.csv";
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round, uploader, originalFilename);

        List<CsvResultStagingRow> rows = new ArrayList<>();
        Set<Long> seenAppIds = new HashSet<>();
        Set<String> seenRolls = new HashSet<>();

        int totalCount = 0;
        int validCount = 0;
        int invalidCount = 0;

        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)
        )) {
            CSVFormat csvFormat = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreHeaderCase(true)
                .setTrim(true)
                .build();

            CSVParser parser = csvFormat.parse(reader);
            Map<String, Integer> headerMap = parser.getHeaderMap();

            if (headerMap == null ||
                !headerMap.containsKey(COL_APP_ID) ||
                !headerMap.containsKey(COL_ROLL) ||
                !headerMap.containsKey(COL_STATUS) ||
                !headerMap.containsKey(COL_NOTE)) {
                throw new IllegalArgumentException(
                    "Missing required CSV header. Required columns: application_id,student_roll,status,note"
                );
            }

            for (CSVRecord record : parser) {
                totalCount++;
                int rowIndex = (int) record.getRecordNumber();

                String rawAppId = record.get(COL_APP_ID);
                String rawRoll = record.get(COL_ROLL);
                String rawStatus = record.get(COL_STATUS);
                String rawNote = record.get(COL_NOTE);

                // Formula-injection neutralization
                String safeRoll = CsvFormulaSanitizer.sanitize(rawRoll);
                String safeStatus = rawStatus != null ? rawStatus.trim().toUpperCase() : "";
                String safeNote = CsvFormulaSanitizer.sanitize(rawNote);

                Long parsedAppId = null;
                boolean rowValid = true;
                List<String> errors = new ArrayList<>();

                // 1. Validate application_id format
                if (rawAppId == null || rawAppId.isBlank()) {
                    rowValid = false;
                    errors.add("Missing application_id");
                } else {
                    try {
                        parsedAppId = Long.parseLong(rawAppId.trim());
                    } catch (NumberFormatException e) {
                        rowValid = false;
                        errors.add("Invalid application_id format (must be a number)");
                    }
                }

                // 2. Validate student_roll format
                if (rawRoll == null || rawRoll.isBlank()) {
                    rowValid = false;
                    errors.add("Missing student_roll");
                }

                // 3. Validate status
                if (safeStatus.isBlank()) {
                    rowValid = false;
                    errors.add("Missing status");
                } else if (!ALLOWED_CSV_STATUSES.contains(safeStatus)) {
                    rowValid = false;
                    errors.add("Invalid status: '" + safeStatus + "'. Allowed: " + ALLOWED_CSV_STATUSES);
                }

                // 4. Validate duplicate within batch
                if (parsedAppId != null) {
                    if (seenAppIds.contains(parsedAppId)) {
                        rowValid = false;
                        errors.add("Duplicate application_id in upload batch: " + parsedAppId);
                    } else {
                        seenAppIds.add(parsedAppId);
                    }
                }

                if (rawRoll != null && !rawRoll.isBlank()) {
                    String rollKey = rawRoll.trim().toUpperCase();
                    if (seenRolls.contains(rollKey)) {
                        rowValid = false;
                        errors.add("Duplicate student_roll in upload batch: " + rawRoll);
                    } else {
                        seenRolls.add(rollKey);
                    }
                }

                // 5. Database validations if appId was parsable
                if (parsedAppId != null) {
                    Optional<DriveApplication> appOpt = driveApplicationRepository.findById(parsedAppId);
                    if (appOpt.isEmpty()) {
                        rowValid = false;
                        errors.add("Unknown application_id: " + parsedAppId);
                    } else {
                        DriveApplication app = appOpt.get();

                        if (!app.getDrive().getId().equals(driveId)) {
                            rowValid = false;
                            errors.add("Application " + parsedAppId + " does not belong to drive " + driveId);
                        }

                        if ("WITHDRAWN".equals(app.getStatus())) {
                            rowValid = false;
                            errors.add("Application " + parsedAppId + " has been withdrawn by candidate");
                        }

                        // Verify roll number match
                        Long studentUserId = app.getStudent().getId();
                        Optional<StudentProfile> profileOpt = studentProfileRepository.findByUser_Id(studentUserId);
                        if (profileOpt.isPresent()) {
                            String expectedRoll = profileOpt.get().getRollNumber();
                            if (expectedRoll != null && rawRoll != null &&
                                !expectedRoll.trim().equalsIgnoreCase(rawRoll.trim())) {
                                rowValid = false;
                                errors.add("Student roll mismatch for application " + parsedAppId +
                                    ": expected '" + expectedRoll + "', got '" + rawRoll + "'");
                            }
                        }

                        // Round participant qualification verification
                        if (round.getRoundSequence() > 1 && previousRound != null) {
                            Optional<DriveRoundResult> prevResult = driveRoundResultRepository
                                .findByRound_IdAndStudent_Id(previousRound.getId(), studentUserId);
                            if (prevResult.isEmpty() || !"QUALIFIED".equals(prevResult.get().getStatus())) {
                                rowValid = false;
                                errors.add("Student did not qualify Round " + previousRound.getRoundSequence() +
                                    " and is not an eligible participant for Round " + round.getRoundSequence());
                            }
                        }
                    }
                }

                String errorMessage = errors.isEmpty() ? null : String.join("; ", errors);
                if (rowValid) {
                    validCount++;
                } else {
                    invalidCount++;
                }

                CsvResultStagingRow row = new CsvResultStagingRow(
                    rowIndex,
                    parsedAppId,
                    safeRoll,
                    safeStatus,
                    safeNote,
                    rowValid,
                    errorMessage
                );
                batch.addRow(row);
                rows.add(row);
            }

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse CSV file: " + e.getMessage(), e);
        }

        if (totalCount == 0) {
            throw new IllegalArgumentException("CSV file contains no data rows");
        }

        batch.setTotalRows(totalCount);
        batch.setValidRows(validCount);
        batch.setInvalidRows(invalidCount);
        // T31: Batch lifecycle: READY if zero validation errors, else VALIDATED_WITH_ERRORS
        batch.setStatus(invalidCount == 0 ? CsvResultStagingBatch.STATUS_READY : CsvResultStagingBatch.STATUS_VALIDATED_WITH_ERRORS);

        CsvResultStagingBatch saved = stagingBatchRepository.save(batch);

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public CsvStagingBatchResponse getStagingBatch(Long driveId, Long roundId, Long batchId) {
        verifyRound(driveId, roundId);
        CsvResultStagingBatch batch = stagingBatchRepository.findByIdAndRound_Id(batchId, roundId)
            .orElseThrow(() -> new IllegalArgumentException("Staging batch not found with id: " + batchId));

        return mapToResponse(batch);
    }

    @Transactional(readOnly = true)
    public List<CsvStagingBatchResponse> getStagingBatchesForRound(Long driveId, Long roundId) {
        verifyRound(driveId, roundId);
        return stagingBatchRepository.findByRound_IdOrderByCreatedAtDesc(roundId).stream()
            .map(this::mapToResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public String generateCsvTemplate(Long driveId, Long roundId) {
        verifyRound(driveId, roundId);

        StringWriter sw = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(sw, CSVFormat.DEFAULT)) {
            printer.printRecord(COL_APP_ID, COL_ROLL, COL_STATUS, COL_NOTE);
            // Sample demonstration row without real student PII
            printer.printRecord("1001", "21CS001", "QUALIFIED", "Strong performance");
            printer.printRecord("1002", "21CS002", "REJECTED", "Did not meet cutoff");
            printer.printRecord("1003", "21CS003", "ON_HOLD", "Awaiting evaluation");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate CSV template", e);
        }

        return sw.toString();
    }

    /**
     * T31: Export error report CSV for a staging batch.
     * Includes stable 1-based source row numbers, row context, validation errors, and formula sanitization.
     */
    @Transactional(readOnly = true)
    public String exportErrorRowsCsv(Long driveId, Long roundId, Long batchId) {
        verifyRound(driveId, roundId);
        CsvResultStagingBatch batch = stagingBatchRepository.findByIdAndRound_Id(batchId, roundId)
            .orElseThrow(() -> new IllegalArgumentException("Staging batch not found with id: " + batchId));

        StringWriter sw = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(sw, CSVFormat.DEFAULT)) {
            printer.printRecord("row_index", "application_id", "student_roll", "status", "note", "error_message");

            for (CsvResultStagingRow row : batch.getRows()) {
                if (!row.isValid()) {
                    printer.printRecord(
                        row.getRowIndex(),
                        row.getParsedApplicationId() != null ? String.valueOf(row.getParsedApplicationId()) : "",
                        CsvFormulaSanitizer.sanitize(row.getParsedStudentRoll()),
                        CsvFormulaSanitizer.sanitize(row.getParsedStatus()),
                        CsvFormulaSanitizer.sanitize(row.getParsedNote()),
                        CsvFormulaSanitizer.sanitize(row.getErrorMessage())
                    );
                }
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to export error report CSV: " + e.getMessage(), e);
        }

        return sw.toString();
    }

    /**
     * T31: Scheduled expiry for stale unpublished staging batches.
     * Never expires published batches. Expired batches cannot be published.
     */
    public int expireOldUnpublishedBatches(int retentionHours) {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(retentionHours);
        List<String> eligibleStatuses = List.of(
            CsvResultStagingBatch.STATUS_UPLOADED,
            CsvResultStagingBatch.STATUS_VALIDATED_WITH_ERRORS,
            CsvResultStagingBatch.STATUS_READY
        );
        List<CsvResultStagingBatch> expiredBatches = stagingBatchRepository
            .findByStatusInAndCreatedAtBefore(eligibleStatuses, cutoff);

        for (CsvResultStagingBatch batch : expiredBatches) {
            batch.setStatus(CsvResultStagingBatch.STATUS_EXPIRED);
        }
        stagingBatchRepository.saveAll(expiredBatches);
        return expiredBatches.size();
    }

    /**
     * T32: Safe CSV Import Publication.
     * Atomic final result write + application state update, optimistic locking, idempotent publish,
     * post-commit notifications, and missing students remain pending.
     */
    public CsvStagingBatchResponse publishStagedResults(
        Long driveId,
        Long roundId,
        Long batchId,
        PublishStagedResultsRequest request,
        String tpoEmail
    ) {
        DriveRound round = driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));

        if (round.isResultsPublished()) {
            throw new IllegalStateException("Round results are already published");
        }

        // Prevent out-of-order publish: Round N can only be published if Round (N - 1) is already published
        DriveRound previousRound = null;
        if (round.getRoundSequence() > 1) {
            previousRound = driveRoundRepository
                .findByDrive_IdAndRoundSequence(driveId, round.getRoundSequence() - 1)
                .orElseThrow(() -> new IllegalStateException(
                    "Previous round (sequence " + (round.getRoundSequence() - 1) + ") not found"
                ));

            if (!previousRound.isResultsPublished()) {
                throw new IllegalStateException(
                    "Cannot publish results for Round " + round.getRoundSequence() +
                    " before Round " + previousRound.getRoundSequence() + " results are published"
                );
            }
        }

        // Concurrency token / optimistic lock check on DriveRound
        if (request != null && request.roundVersion() != null) {
            if (!request.roundVersion().equals(round.getVersion())) {
                throw new IllegalStateException("Stale round version: round was modified concurrently. Please refresh.");
            }
        }

        CsvResultStagingBatch batch = stagingBatchRepository.findByIdAndRound_Id(batchId, roundId)
            .orElseThrow(() -> new IllegalArgumentException("Staging batch not found with id: " + batchId));

        // Concurrency token / optimistic lock check on CsvResultStagingBatch
        if (request != null && request.batchVersion() != null) {
            if (!request.batchVersion().equals(batch.getVersion())) {
                throw new IllegalStateException("Stale batch version: batch was modified concurrently. Please refresh.");
            }
        }

        // Check batch lifecycle constraints
        if (CsvResultStagingBatch.STATUS_PUBLISHED.equals(batch.getStatus())) {
            throw new IllegalStateException("Staging batch has already been published");
        }

        if (CsvResultStagingBatch.STATUS_EXPIRED.equals(batch.getStatus())) {
            throw new IllegalStateException("Cannot publish an expired staging batch. Please upload a new CSV.");
        }

        if (!CsvResultStagingBatch.STATUS_READY.equals(batch.getStatus())) {
            throw new IllegalStateException(
                "Batch is not in READY state (current status: " + batch.getStatus() +
                "). Only batches with zero validation errors can be published."
            );
        }

        if (batch.getInvalidRows() > 0) {
            throw new IllegalStateException("Cannot publish batch with " + batch.getInvalidRows() + " invalid rows");
        }

        List<CsvResultStagingRow> rows = batch.getRows();
        if (rows.isEmpty()) {
            throw new IllegalStateException("Cannot publish an empty batch");
        }

        User tpo = userRepository.findByEmail(tpoEmail).orElse(null);

        // Pre-publication revalidation against current live persisted state
        Set<Long> processedStudents = new HashSet<>();
        for (CsvResultStagingRow row : rows) {
            if (!row.isValid()) {
                throw new IllegalStateException("Cannot publish batch containing invalid row at index " + row.getRowIndex());
            }

            Long appId = row.getParsedApplicationId();
            DriveApplication app = driveApplicationRepository.findById(appId)
                .orElseThrow(() -> new IllegalStateException("Application " + appId + " no longer exists"));

            if (!app.getDrive().getId().equals(driveId)) {
                throw new IllegalStateException("Application " + appId + " does not belong to drive " + driveId);
            }

            if ("WITHDRAWN".equals(app.getStatus())) {
                throw new IllegalStateException("Application " + appId + " has been withdrawn by candidate");
            }

            Long studentUserId = app.getStudent().getId();
            if (!processedStudents.add(studentUserId)) {
                throw new IllegalStateException("Duplicate student evaluation in batch for student ID: " + studentUserId);
            }

            // Student roll verification against live profile
            Optional<StudentProfile> profileOpt = studentProfileRepository.findByUser_Id(studentUserId);
            if (profileOpt.isPresent()) {
                String expectedRoll = profileOpt.get().getRollNumber();
                if (expectedRoll != null && row.getParsedStudentRoll() != null &&
                    !expectedRoll.trim().equalsIgnoreCase(row.getParsedStudentRoll().trim())) {
                    throw new IllegalStateException("Student roll mismatch for application " + appId);
                }
            }

            // Round eligibility revalidation
            if (round.getRoundSequence() > 1 && previousRound != null) {
                Optional<DriveRoundResult> prevResult = driveRoundResultRepository
                    .findByRound_IdAndStudent_Id(previousRound.getId(), studentUserId);
                if (prevResult.isEmpty() || !"QUALIFIED".equals(prevResult.get().getStatus())) {
                    throw new IllegalStateException("Student ID " + studentUserId + " is not qualified for Round " + round.getRoundSequence());
                }
            }
        }

        // Atomic publish: Write DriveRoundResult, update DriveApplication status, enqueue companion notifications
        Map<Long, DriveRoundResult> existingResults = driveRoundResultRepository.findByRound_Id(roundId)
            .stream()
            .collect(Collectors.toMap(r -> r.getStudent().getId(), Function.identity(), (a, b) -> a));

        for (CsvResultStagingRow row : rows) {
            DriveApplication app = driveApplicationRepository.findById(row.getParsedApplicationId()).get();
            User student = app.getStudent();
            String status = row.getParsedStatus();
            String note = row.getParsedNote();

            DriveRoundResult result = existingResults.get(student.getId());
            if (result == null) {
                result = new DriveRoundResult(
                    round,
                    student,
                    status,
                    null,
                    note,
                    tpo
                );
            } else {
                result.setStatus(status);
                result.setRemarks(note);
                result.setEnteredBy(tpo);
            }
            driveRoundResultRepository.save(result);

            // Update application status according to domain rules
            // Missing students remain in their existing state - no hidden reject!
            String oldStatus = app.getStatus();
            String newStatus = null;
            if ("REJECTED".equals(status)) {
                newStatus = "REJECTED";
            } else if ("QUALIFIED".equals(status)) {
                newStatus = "SHORTLISTED";
            }

            if (newStatus != null && !newStatus.equals(oldStatus) && !"WITHDRAWN".equals(oldStatus)) {
                app.setStatus(newStatus);
                driveApplicationRepository.save(app);

                if (tpo != null) {
                    DriveApplicationAuditLog appAudit = new DriveApplicationAuditLog();
                    appAudit.setApplication(app);
                    appAudit.setActor(tpo);
                    appAudit.setEventType("STATUS_CHANGE");
                    appAudit.setFromStatus(oldStatus);
                    appAudit.setToStatus(newStatus);
                    appAudit.setReason("Round " + round.getRoundSequence() + " CSV results published: " + status);
                    driveApplicationAuditLogRepository.save(appAudit);
                }
            }

            // Enqueue companion notification after commit
            if (student.getEmail() != null) {
                String studentEmail = student.getEmail();
                String payload = "{\"to\":\"" + studentEmail + "\",\"subject\":\"Results Published: " + round.getName() + "\",\"body\":\"Results for round '" + round.getName() + "' have been published from CSV import. Your status is: " + status + "\"}";
                jobQueueService.enqueueAfterCommit("EMAIL", payload, Instant.now());
            }
        }

        // Update Round state
        round.setResultsPublished(true);
        round.setPublishedAt(LocalDateTime.now());
        round.setStatus("COMPLETED");
        driveRoundRepository.save(round);

        // Update Batch state to PUBLISHED
        batch.setStatus(CsvResultStagingBatch.STATUS_PUBLISHED);
        CsvResultStagingBatch publishedBatch = stagingBatchRepository.save(batch);

        if (tpo != null) {
            driveRoundAuditLogRepository.save(new DriveRoundAuditLog(
                round,
                "CSV_RESULTS_PUBLISHED",
                "Published " + rows.size() + " staged result(s) from batch ID " + batch.getId() + " (" + batch.getOriginalFilename() + ")",
                tpo
            ));
        }

        return mapToResponse(publishedBatch);
    }

    private DriveRound verifyRound(Long driveId, Long roundId) {
        return driveRoundRepository.findByIdAndDrive_Id(roundId, driveId)
            .orElseThrow(() -> new IllegalArgumentException("Round not found with id: " + roundId));
    }

    private CsvStagingBatchResponse mapToResponse(CsvResultStagingBatch batch) {
        List<CsvStagingRowResponse> rowResponses = batch.getRows().stream()
            .map(r -> new CsvStagingRowResponse(
                r.getId(),
                r.getRowIndex(),
                r.getParsedApplicationId(),
                r.getParsedStudentRoll(),
                r.getParsedStatus(),
                r.getParsedNote(),
                r.isValid(),
                r.getErrorMessage()
            ))
            .toList();

        return new CsvStagingBatchResponse(
            batch.getId(),
            batch.getRound().getId(),
            batch.getRound().getRoundSequence(),
            batch.getRound().getName(),
            batch.getOriginalFilename(),
            batch.getTotalRows(),
            batch.getValidRows(),
            batch.getInvalidRows(),
            batch.getStatus(),
            batch.getVersion(),
            batch.getCreatedAt(),
            rowResponses
        );
    }
}
