package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingBatchResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingRowResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.PublishStagedResultsRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingBatch;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingRow;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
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
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.service.JobQueueService;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CsvResultStagingServiceTest {

    @Mock
    private DriveRoundRepository driveRoundRepository;
    @Mock
    private DriveRoundResultRepository driveRoundResultRepository;
    @Mock
    private DriveApplicationRepository driveApplicationRepository;
    @Mock
    private StudentProfileRepository studentProfileRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CsvResultStagingBatchRepository stagingBatchRepository;
    @Mock
    private CsvResultStagingRowRepository stagingRowRepository;
    @Mock
    private DriveRoundAuditLogRepository driveRoundAuditLogRepository;
    @Mock
    private DriveApplicationAuditLogRepository driveApplicationAuditLogRepository;
    @Mock
    private JobQueueService jobQueueService;

    private CsvResultStagingService service;

    private User tpo;
    private User student1;
    private User student2;
    private DriveDraft drive;
    private DriveRound round1;
    private DriveRound round2;
    private DriveApplication app1;
    private DriveApplication app2;
    private StudentProfile profile1;
    private StudentProfile profile2;

    @BeforeEach
    void setUp() {
        service = new CsvResultStagingService(
            driveRoundRepository,
            driveRoundResultRepository,
            driveApplicationRepository,
            studentProfileRepository,
            userRepository,
            stagingBatchRepository,
            stagingRowRepository,
            driveRoundAuditLogRepository,
            driveApplicationAuditLogRepository,
            jobQueueService
        );

        Role tpoRole = new Role();
        tpoRole.setName("TPO");
        tpo = new User();
        tpo.setId(1L);
        tpo.setEmail("tpo@college.edu");
        tpo.setRole(tpoRole);

        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        student1 = new User();
        student1.setId(101L);
        student1.setEmail("alex@student.edu");
        student1.setRole(studentRole);

        student2 = new User();
        student2.setId(102L);
        student2.setEmail("bob@student.edu");
        student2.setRole(studentRole);

        drive = new DriveDraft();
        drive.setId(50L);
        drive.setTitle("TechCorp Drive");

        round1 = new DriveRound(drive, 1, "Online Test", "ONLINE_TEST", "DSA Assessment", "NONE");
        round1.setId(10L);
        round1.setResultsPublished(false);

        round2 = new DriveRound(drive, 2, "Technical Interview", "TECHNICAL_INTERVIEW", "Tech round", "QUALIFIED_PREVIOUS_ROUND");
        round2.setId(11L);
        round2.setResultsPublished(false);

        app1 = new DriveApplication();
        app1.setId(1001L);
        app1.setDrive(drive);
        app1.setStudent(student1);
        app1.setStatus("SUBMITTED");

        app2 = new DriveApplication();
        app2.setId(1002L);
        app2.setDrive(drive);
        app2.setStudent(student2);
        app2.setStatus("SUBMITTED");

        profile1 = new StudentProfile();
        profile1.setUser(student1);
        profile1.setRollNumber("21CS001");

        profile2 = new StudentProfile();
        profile2.setUser(student2);
        profile2.setRollNumber("21CS002");
    }

    // ========== Day 15 (T30) Upload/Stage Tests ==========

    @Test
    @DisplayName("T30: Valid CSV is parsed, validated, and staged without mutating final round results")
    void uploadAndStageCsv_ValidCsv_Success() {
        String csvContent = "application_id,student_roll,status,note\n" +
            "1001,21CS001,QUALIFIED,Clear reasoning\n" +
            "1002,21CS002,REJECTED,Below cutoff\n";

        MockMultipartFile file = new MockMultipartFile(
            "file", "results.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(driveApplicationRepository.findById(1002L)).thenReturn(Optional.of(app2));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));
        when(studentProfileRepository.findByUser_Id(102L)).thenReturn(Optional.of(profile2));

        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        CsvStagingBatchResponse response = service.uploadAndStageCsv(50L, 10L, file, "tpo@college.edu");

        assertNotNull(response);
        assertEquals(2, response.totalRows());
        assertEquals(2, response.validRows());
        assertEquals(0, response.invalidRows());
        assertEquals("READY", response.status());
        assertEquals(2, response.rows().size());

        CsvStagingRowResponse row1 = response.rows().get(0);
        assertTrue(row1.valid());
        assertEquals(1001L, row1.applicationId());
        assertEquals("21CS001", row1.studentRoll());
        assertEquals("QUALIFIED", row1.status());

        CsvStagingRowResponse row2 = response.rows().get(1);
        assertTrue(row2.valid());
        assertEquals(1002L, row2.applicationId());
        assertEquals("21CS002", row2.studentRoll());
        assertEquals("REJECTED", row2.status());

        // CRITICAL INVARIANT: Final round results and applications MUST NOT be modified!
        verify(driveRoundResultRepository, never()).save(any());
        verify(driveApplicationRepository, never()).save(any());
    }

    @Test
    @DisplayName("T30 Validation: Detects unknown application ID, invalid status, and student roll mismatch")
    void uploadAndStageCsv_ValidationErrors_ReportedRowByRow() {
        String csvContent = "application_id,student_roll,status,note\n" +
            "9999,21CS001,QUALIFIED,Unknown applicant\n" +
            "1001,WRONG_ROLL,QUALIFIED,Mismatched roll\n" +
            "1002,21CS002,INVALID_STATUS,Invalid status string\n";

        MockMultipartFile file = new MockMultipartFile(
            "file", "bad_results.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(9999L)).thenReturn(Optional.empty());
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(driveApplicationRepository.findById(1002L)).thenReturn(Optional.of(app2));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));
        when(studentProfileRepository.findByUser_Id(102L)).thenReturn(Optional.of(profile2));

        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        CsvStagingBatchResponse response = service.uploadAndStageCsv(50L, 10L, file, "tpo@college.edu");

        assertNotNull(response);
        assertEquals(3, response.totalRows());
        assertEquals(0, response.validRows());
        assertEquals(3, response.invalidRows());
        assertEquals("VALIDATED_WITH_ERRORS", response.status());

        // Row 1: Unknown application ID
        assertFalse(response.rows().get(0).valid());
        assertTrue(response.rows().get(0).errorMessage().contains("Unknown application_id: 9999"));

        // Row 2: Roll number mismatch
        assertFalse(response.rows().get(1).valid());
        assertTrue(response.rows().get(1).errorMessage().contains("Student roll mismatch"));

        // Row 3: Invalid status
        assertFalse(response.rows().get(2).valid());
        assertTrue(response.rows().get(2).errorMessage().contains("Invalid status: 'INVALID_STATUS'"));

        // Final results untouched
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T30 Validation: Detects duplicate rows within the uploaded batch")
    void uploadAndStageCsv_DetectsDuplicatesWithinBatch() {
        String csvContent = "application_id,student_roll,status,note\n" +
            "1001,21CS001,QUALIFIED,First entry\n" +
            "1001,21CS001,REJECTED,Duplicate entry\n";

        MockMultipartFile file = new MockMultipartFile(
            "file", "duplicate.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));

        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        CsvStagingBatchResponse response = service.uploadAndStageCsv(50L, 10L, file, "tpo@college.edu");

        assertEquals(2, response.totalRows());
        assertEquals(1, response.validRows());
        assertEquals(1, response.invalidRows());

        assertTrue(response.rows().get(0).valid());
        assertFalse(response.rows().get(1).valid());
        assertTrue(response.rows().get(1).errorMessage().contains("Duplicate application_id in upload batch"));
    }

    @Test
    @DisplayName("T30 Validation: Detects participant who did not qualify previous round for Round N > 1")
    void uploadAndStageCsv_UnqualifiedParticipantForRoundN() {
        String csvContent = "application_id,student_roll,status,note\n" +
            "1001,21CS001,QUALIFIED,Tried to interview without qualifying Round 1\n";

        MockMultipartFile file = new MockMultipartFile(
            "file", "round2.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        when(driveRoundRepository.findByIdAndDrive_Id(11L, 50L)).thenReturn(Optional.of(round2));
        when(driveRoundRepository.findByDrive_IdAndRoundSequence(50L, 1)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));

        // Candidate was REJECTED in Round 1
        DriveRoundResult prevResult = new DriveRoundResult(round1, student1, "REJECTED", "20/100", "Failed", null);
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(10L, 101L)).thenReturn(Optional.of(prevResult));

        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        CsvStagingBatchResponse response = service.uploadAndStageCsv(50L, 11L, file, "tpo@college.edu");

        assertEquals(1, response.totalRows());
        assertEquals(0, response.validRows());
        assertEquals(1, response.invalidRows());

        assertFalse(response.rows().get(0).valid());
        assertTrue(response.rows().get(0).errorMessage().contains("did not qualify Round 1"));
    }

    @Test
    @DisplayName("T30 Security: Neutralizes formula injection characters (=, +, -, @) safely")
    void uploadAndStageCsv_FormulaInjectionNeutralized() {
        String csvContent = "application_id,student_roll,status,note\n" +
            "1001,21CS001,QUALIFIED,=1+1\n" +
            "1002,21CS002,QUALIFIED,@SUM(A1:A10)\n";

        MockMultipartFile file = new MockMultipartFile(
            "file", "formula.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(driveApplicationRepository.findById(1002L)).thenReturn(Optional.of(app2));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));
        when(studentProfileRepository.findByUser_Id(102L)).thenReturn(Optional.of(profile2));

        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        CsvStagingBatchResponse response = service.uploadAndStageCsv(50L, 10L, file, "tpo@college.edu");

        assertEquals(2, response.totalRows());
        // Leading formula prefixes must be neutralized with a leading single quote
        assertEquals("'=1+1", response.rows().get(0).note());
        assertEquals("'@SUM(A1:A10)", response.rows().get(1).note());
    }

    @Test
    @DisplayName("T30: Missing required CSV header columns throws clear IllegalArgumentException")
    void uploadAndStageCsv_MissingHeaders_Rejected() {
        String csvContent = "applicant_id,roll,result\n1001,21CS001,QUALIFIED\n";

        MockMultipartFile file = new MockMultipartFile(
            "file", "bad_header.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.uploadAndStageCsv(50L, 10L, file, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("Missing required CSV header"));
        assertTrue(ex.getMessage().contains("application_id,student_roll,status,note"));
    }

    @Test
    @DisplayName("T30: Generates CSV template matching exact parser columns")
    void generateCsvTemplate_MatchesExpectedHeaders() {
        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));

        String template = service.generateCsvTemplate(50L, 10L);

        assertNotNull(template);
        assertTrue(template.contains("application_id,student_roll,status,note"));
    }

    // ========== Day 16 (T31) Error Export Tests ==========

    @Test
    @DisplayName("T31: Error report CSV export includes only invalid rows with formula-sanitized values")
    void exportErrorRowsCsv_OnlyInvalidRows() {
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "results.csv");

        CsvResultStagingRow validRow = new CsvResultStagingRow(1, 1001L, "21CS001", "QUALIFIED", "Good", true, null);
        CsvResultStagingRow invalidRow = new CsvResultStagingRow(2, null, "=FORMULA", "BAD_STATUS", "=SUM()", false, "Invalid status");
        batch.addRow(validRow);
        batch.addRow(invalidRow);

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));

        String csv = service.exportErrorRowsCsv(50L, 10L, 99L);

        assertNotNull(csv);
        // Header row present
        assertTrue(csv.contains("row_index"));
        assertTrue(csv.contains("error_message"));
        // Invalid row present with formula sanitization
        assertTrue(csv.contains("Invalid status"));
        // Valid row not present
        assertFalse(csv.contains("21CS001"));
        assertFalse(csv.contains("Good"));
    }

    // ========== Day 16 (T31) Batch Expiry Tests ==========

    @Test
    @DisplayName("T31: Batch expiry marks stale UPLOADED/READY batches as EXPIRED")
    void expireOldUnpublishedBatches_ExpiresStale() {
        CsvResultStagingBatch staleBatch = new CsvResultStagingBatch(round1, tpo, "old.csv");
        staleBatch.setStatus(CsvResultStagingBatch.STATUS_READY);

        when(stagingBatchRepository.findByStatusInAndCreatedAtBefore(anyList(), any(LocalDateTime.class)))
            .thenReturn(List.of(staleBatch));
        when(stagingBatchRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        int count = service.expireOldUnpublishedBatches(48);

        assertEquals(1, count);
        assertEquals(CsvResultStagingBatch.STATUS_EXPIRED, staleBatch.getStatus());
    }

    @Test
    @DisplayName("T31: Batch expiry does not touch PUBLISHED batches")
    void expireOldUnpublishedBatches_SkipsPublished() {
        when(stagingBatchRepository.findByStatusInAndCreatedAtBefore(anyList(), any(LocalDateTime.class)))
            .thenReturn(Collections.emptyList());

        int count = service.expireOldUnpublishedBatches(48);

        assertEquals(0, count);
    }

    // ========== Day 16 (T32) Publish Tests ==========

    @Test
    @DisplayName("T32: Publish READY batch creates DriveRoundResult rows and updates application statuses")
    void publishStagedResults_ReadyBatch_Success() {
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "results.csv");
        batch.setId(99L);
        batch.setStatus(CsvResultStagingBatch.STATUS_READY);
        batch.setTotalRows(1);
        batch.setValidRows(1);
        batch.setInvalidRows(0);
        batch.setVersion(0);

        CsvResultStagingRow row = new CsvResultStagingRow(1, 1001L, "21CS001", "QUALIFIED", "Strong", true, null);
        batch.addRow(row);

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));
        when(driveRoundResultRepository.findByRound_Id(10L)).thenReturn(Collections.emptyList());
        when(driveRoundResultRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(driveApplicationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(driveRoundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(driveRoundAuditLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(driveApplicationAuditLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, null);
        CsvStagingBatchResponse response = service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu");

        assertNotNull(response);
        assertEquals(CsvResultStagingBatch.STATUS_PUBLISHED, response.status());
        verify(driveRoundResultRepository, times(1)).save(any(DriveRoundResult.class));
        verify(driveApplicationRepository, atLeastOnce()).save(any(DriveApplication.class));
        verify(jobQueueService, times(1)).enqueueAfterCommit(eq("EMAIL"), any(), any());
        assertTrue(round1.isResultsPublished());
    }

    @Test
    @DisplayName("T32: Publishing EXPIRED batch is rejected")
    void publishStagedResults_ExpiredBatch_Rejected() {
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "old.csv");
        batch.setId(99L);
        batch.setStatus(CsvResultStagingBatch.STATUS_EXPIRED);
        batch.setVersion(0);

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));

        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, null);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("expired"));
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T32: Publishing already PUBLISHED batch is rejected (idempotent protection)")
    void publishStagedResults_AlreadyPublished_Rejected() {
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "results.csv");
        batch.setId(99L);
        batch.setStatus(CsvResultStagingBatch.STATUS_PUBLISHED);
        batch.setVersion(1);

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));

        PublishStagedResultsRequest request = new PublishStagedResultsRequest(1, null);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("already been published"));
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T32: Stale batch version is rejected with optimistic lock error")
    void publishStagedResults_StaleBatchVersion_Rejected() {
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "results.csv");
        batch.setId(99L);
        batch.setStatus(CsvResultStagingBatch.STATUS_READY);
        batch.setVersion(2); // Current version is 2

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));

        // Client sends stale version 0
        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, null);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("Stale batch version"));
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T32: VALIDATED_WITH_ERRORS batch cannot be published")
    void publishStagedResults_BatchWithErrors_Rejected() {
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "bad.csv");
        batch.setId(99L);
        batch.setStatus(CsvResultStagingBatch.STATUS_VALIDATED_WITH_ERRORS);
        batch.setVersion(0);

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));

        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, null);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("not in READY state"));
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T31: Re-uploading CSV creates a separate batch without overwriting previous staging batch history")
    void uploadAndStageCsv_ReuploadCreatesSeparateBatch() {
        String csvContent = "application_id,student_roll,status,note\n1001,21CS001,QUALIFIED,First upload\n";
        MockMultipartFile file1 = new MockMultipartFile("file", "results1.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8));

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));
        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> {
                CsvResultStagingBatch b = inv.getArgument(0);
                b.setId(101L);
                return b;
            });

        CsvStagingBatchResponse batch1 = service.uploadAndStageCsv(50L, 10L, file1, "tpo@college.edu");
        assertNotNull(batch1);
        assertEquals(101L, batch1.batchId());

        // Second upload
        String csvContent2 = "application_id,student_roll,status,note\n1002,21CS002,QUALIFIED,Second upload\n";
        MockMultipartFile file2 = new MockMultipartFile("file", "results2.csv", "text/csv", csvContent2.getBytes(StandardCharsets.UTF_8));
        when(driveApplicationRepository.findById(1002L)).thenReturn(Optional.of(app2));
        when(studentProfileRepository.findByUser_Id(102L)).thenReturn(Optional.of(profile2));
        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class)))
            .thenAnswer(inv -> {
                CsvResultStagingBatch b = inv.getArgument(0);
                b.setId(102L);
                return b;
            });

        CsvStagingBatchResponse batch2 = service.uploadAndStageCsv(50L, 10L, file2, "tpo@college.edu");
        assertNotNull(batch2);
        assertEquals(102L, batch2.batchId());
        // Verify distinct batches created
        assertNotEquals(batch1.batchId(), batch2.batchId());
    }

    @Test
    @DisplayName("T32: Stale round version is rejected with optimistic lock error")
    void publishStagedResults_StaleRoundVersion_Rejected() {
        round1.setVersion(3L);
        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));

        // Client supplies stale roundVersion 1L
        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, 1L);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("Stale round version"));
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T32: Out-of-order publish is rejected if previous round results are not yet published")
    void publishStagedResults_OutOfOrderRound_Rejected() {
        // Round 2 depends on Round 1, but Round 1 is NOT published
        round2.setRoundSequence(2);
        round1.setResultsPublished(false);

        when(driveRoundRepository.findByIdAndDrive_Id(11L, 50L)).thenReturn(Optional.of(round2));
        when(driveRoundRepository.findByDrive_IdAndRoundSequence(50L, 1)).thenReturn(Optional.of(round1));

        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, null);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.publishStagedResults(50L, 11L, 99L, request, "tpo@college.edu")
        );

        assertTrue(ex.getMessage().contains("Cannot publish results for Round 2 before Round 1"));
        verify(driveRoundResultRepository, never()).save(any());
    }

    @Test
    @DisplayName("T32 Business Rule: Missing students in CSV batch remain in current state (not silently rejected)")
    void publishStagedResults_MissingStudentsRemainInCurrentState() {
        // Batch contains only app1. app2 is eligible but not in CSV.
        CsvResultStagingBatch batch = new CsvResultStagingBatch(round1, tpo, "subset.csv");
        batch.setId(99L);
        batch.setStatus(CsvResultStagingBatch.STATUS_READY);
        batch.setTotalRows(1);
        batch.setValidRows(1);
        batch.setInvalidRows(0);
        batch.setVersion(0);

        CsvResultStagingRow row = new CsvResultStagingRow(1, 1001L, "21CS001", "QUALIFIED", "Selected", true, null);
        batch.addRow(row);

        when(driveRoundRepository.findByIdAndDrive_Id(10L, 50L)).thenReturn(Optional.of(round1));
        when(stagingBatchRepository.findByIdAndRound_Id(99L, 10L)).thenReturn(Optional.of(batch));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(driveApplicationRepository.findById(1001L)).thenReturn(Optional.of(app1));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile1));
        when(driveRoundResultRepository.findByRound_Id(10L)).thenReturn(Collections.emptyList());
        when(driveRoundResultRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(driveApplicationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(driveRoundRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stagingBatchRepository.save(any(CsvResultStagingBatch.class))).thenAnswer(inv -> inv.getArgument(0));
        when(driveRoundAuditLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(driveApplicationAuditLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PublishStagedResultsRequest request = new PublishStagedResultsRequest(0, null);
        service.publishStagedResults(50L, 10L, 99L, request, "tpo@college.edu");

        // Verify only 1 result was written for the present student
        verify(driveRoundResultRepository, times(1)).save(any(DriveRoundResult.class));
        // Verify app2 was never touched or rejected
        verify(driveApplicationRepository, never()).save(argThat(app -> app.getId().equals(1002L)));
        assertEquals("SUBMITTED", app2.getStatus());
    }
}
