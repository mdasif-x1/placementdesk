package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingBatchResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingRowResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingBatch;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CsvResultStagingBatchRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CsvResultStagingRowRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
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
            stagingRowRepository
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
        assertEquals("VALIDATED", response.status());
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
        assertEquals("STAGED", response.status());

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
}
