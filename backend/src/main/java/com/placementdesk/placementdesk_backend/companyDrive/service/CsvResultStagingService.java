package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingBatchResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingRowResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingBatch;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingRow;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CsvResultStagingBatchRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CsvResultStagingRowRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

    public CsvResultStagingService(
        DriveRoundRepository driveRoundRepository,
        DriveRoundResultRepository driveRoundResultRepository,
        DriveApplicationRepository driveApplicationRepository,
        StudentProfileRepository studentProfileRepository,
        UserRepository userRepository,
        CsvResultStagingBatchRepository stagingBatchRepository,
        CsvResultStagingRowRepository stagingRowRepository
    ) {
        this.driveRoundRepository = driveRoundRepository;
        this.driveRoundResultRepository = driveRoundResultRepository;
        this.driveApplicationRepository = driveApplicationRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.userRepository = userRepository;
        this.stagingBatchRepository = stagingBatchRepository;
        this.stagingRowRepository = stagingRowRepository;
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
        batch.setStatus(invalidCount == 0 ? "VALIDATED" : "STAGED");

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
        DriveRound round = verifyRound(driveId, roundId);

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
            batch.getCreatedAt(),
            rowResponses
        );
    }
}
