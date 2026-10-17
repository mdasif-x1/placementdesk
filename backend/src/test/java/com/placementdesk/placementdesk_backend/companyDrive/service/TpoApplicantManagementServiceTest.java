package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ApplicantReviewResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TpoApplicantManagementServiceTest {

    private static final Long DRIVE_ID = 200L;
    private static final Long STUDENT_ID = 101L;

    @Mock
    private DriveApplicationRepository applicationRepository;
    @Mock
    private DriveDraftRepository driveDraftRepository;
    @Mock
    private StudentProfileRepository studentProfileRepository;
    @Mock
    private AcademicRecordRepository academicRecordRepository;
    @Mock
    private DriveCriteriaSnapshotRepository driveCriteriaSnapshotRepository;

    private TpoApplicantManagementService service;
    private DriveDraft drive;
    private User student;
    private DriveApplication application;
    private StudentProfile profile;
    private AcademicRecord academicRecord;

    @BeforeEach
    void setUp() {
        service = new TpoApplicantManagementService(
            applicationRepository,
            driveDraftRepository,
            studentProfileRepository,
            academicRecordRepository,
            driveCriteriaSnapshotRepository
        );

        Company company = new Company();
        company.setId(10L);
        company.setName("Acme Corp");

        drive = new DriveDraft();
        drive.setId(DRIVE_ID);
        drive.setTitle("Software Engineer");
        drive.setCompany(company);
        drive.setStatus("PUBLISHED");

        student = new User();
        student.setId(STUDENT_ID);
        student.setEmail("student@college.edu");

        application = new DriveApplication();
        application.setId(501L);
        application.setDrive(drive);
        application.setStudent(student);
        application.setStatus("SUBMITTED");
        application.setCriteriaVersion(1);
        application.setAcademicVersion(2L);
        application.setResumeVersionId(3L);
        application.setAppliedAt(LocalDateTime.of(2026, 10, 15, 10, 30));

        profile = new StudentProfile();
        profile.setId(301L);
        profile.setUser(student);
        profile.setFullName("Rahul Sharma");
        profile.setRollNumber("CS2026001");
        profile.setBranch("CSE");
        profile.setBatch("2026");

        academicRecord = new AcademicRecord();
        academicRecord.setId(401L);
        academicRecord.setStudentProfile(profile);
        academicRecord.setCgpa(new BigDecimal("8.75"));
        academicRecord.setBacklogCount(0);
    }

    @Test
    void findApplicantsShouldReturnPaginatedAndEnrichedResponses() {
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));
        when(driveCriteriaSnapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(DRIVE_ID))
            .thenReturn(Optional.empty());
        when(applicationRepository.findDriveApplicants(
            eq(DRIVE_ID), eq(null), eq(null), eq(null), eq(null),
            eq(null), eq(null), eq(null), any(), anyBoolean(), any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(application)));
        when(studentProfileRepository.findByUser_IdIn(List.of(STUDENT_ID))).thenReturn(List.of(profile));
        when(academicRecordRepository.findByStudentProfile_User_IdIn(List.of(STUDENT_ID))).thenReturn(List.of(academicRecord));

        Page<ApplicantReviewResponse> result = service.findApplicants(
            DRIVE_ID, null, null, null, null, 0, 20
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        ApplicantReviewResponse applicant = result.getContent().get(0);
        assertEquals(501L, applicant.applicationId());
        assertEquals(DRIVE_ID, applicant.driveId());
        assertEquals("Acme Corp", applicant.companyName());
        assertEquals("Software Engineer", applicant.driveTitle());
        assertEquals(STUDENT_ID, applicant.studentId());
        assertEquals("Rahul Sharma", applicant.studentName());
        assertEquals("CS2026001", applicant.rollNumber());
        assertEquals("student@college.edu", applicant.email());
        assertEquals("CSE", applicant.branch());
        assertEquals("2026", applicant.batch());
        assertEquals(new BigDecimal("8.75"), applicant.cgpa());
        assertEquals(0, applicant.backlogCount());
        assertEquals("SUBMITTED", applicant.applicationStatus());
    }

    @Test
    void findApplicantsShouldRejectWhenDriveNotFound() {
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.findApplicants(DRIVE_ID, null, null, null, null, 0, 20)
        );
        assertEquals("Drive not found", ex.getMessage());
    }

    @Test
    void findApplicantsShouldRejectInvalidPagination() {
        IllegalArgumentException ex1 = assertThrows(
            IllegalArgumentException.class,
            () -> service.findApplicants(DRIVE_ID, null, null, null, null, -1, 20)
        );
        assertEquals("Page number cannot be negative", ex1.getMessage());

        IllegalArgumentException ex2 = assertThrows(
            IllegalArgumentException.class,
            () -> service.findApplicants(DRIVE_ID, null, null, null, null, 0, 0)
        );
        assertEquals("Page size must be between 1 and 100", ex2.getMessage());

        IllegalArgumentException ex3 = assertThrows(
            IllegalArgumentException.class,
            () -> service.findApplicants(DRIVE_ID, null, null, null, null, 0, 101)
        );
        assertEquals("Page size must be between 1 and 100", ex3.getMessage());
    }

    @Test
    void findApplicantsShouldRejectUnsupportedStatus() {
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.findApplicants(DRIVE_ID, null, "INVALID_STATUS", null, null, 0, 20)
        );
        assertTrue(ex.getMessage().contains("Unsupported application status"));
    }

    @Test
    void findApplicantsShouldRejectUnsupportedEligibilityFilter() {
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.findApplicants(DRIVE_ID, null, null, null, "INVALID_REASON", 0, 20)
        );
        assertTrue(ex.getMessage().contains("Unsupported eligibility filter"));
    }

    @Test
    void exportApplicantsCsvShouldIncludeStudentIdAtColumnFourAndSanitizeFormulas() throws Exception {
        // Setup applicant with formula injection payload in name and withdrawal reason
        profile.setFullName("=cmd|' /C calc'!A0");
        application.setStatus("WITHDRAWN");
        application.setWithdrawnAt(LocalDateTime.of(2026, 10, 16, 14, 0));
        application.setWithdrawalReason("@SUM(1+1)");

        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));
        when(driveCriteriaSnapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(DRIVE_ID))
            .thenReturn(Optional.empty());
        when(applicationRepository.findAllDriveApplicants(
            eq(DRIVE_ID), eq(null), eq(null), eq(null), eq(null),
            eq(null), eq(null), eq(null), any(), anyBoolean()
        )).thenReturn(List.of(application));
        when(studentProfileRepository.findByUser_IdIn(List.of(STUDENT_ID))).thenReturn(List.of(profile));
        when(academicRecordRepository.findByStudentProfile_User_IdIn(List.of(STUDENT_ID))).thenReturn(List.of(academicRecord));

        StringWriter writer = new StringWriter();
        service.exportApplicantsCsv(DRIVE_ID, null, null, null, null, writer);

        String csvOutput = writer.toString();
        assertNotNull(csvOutput);

        CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().build().parse(new StringReader(csvOutput));
        List<String> headers = parser.getHeaderNames();

        // Exact header index 4 verification
        assertEquals("Student ID", headers.get(4));
        assertEquals("Drive Title", headers.get(3));
        assertEquals("Student Name", headers.get(5));

        List<CSVRecord> records = parser.getRecords();
        assertEquals(1, records.size());
        CSVRecord row = records.get(0);

        // Exact row value index 4 verification: student ID 101
        assertEquals(String.valueOf(STUDENT_ID), row.get(4));
        assertEquals("501", row.get(0)); // Application ID
        assertEquals("200", row.get(1)); // Drive ID
        assertEquals("Acme Corp", row.get(2)); // Company Name
        assertEquals("Software Engineer", row.get(3)); // Drive Title

        // Verify formula injection prefixes are neutralized with leading quote
        assertTrue(csvOutput.contains("'=cmd|' /C calc'!A0"));
        assertTrue(csvOutput.contains("'@SUM(1+1)"));

        // Verify numeric CGPA is preserved without corruption
        assertTrue(csvOutput.contains("8.75"));

        // Verify sensitive data like password hash is NOT present
        assertTrue(!csvOutput.contains("password"));
        assertTrue(!csvOutput.contains("passwordHash"));
    }

    @Test
    void exportApplicantsCsvShouldHandleCommasAndQuotesSafely() throws Exception {
        // Setup applicant with commas, quotes, line breaks in name/title
        drive.setTitle("Lead Architect, \"Cloud & AI\"");
        profile.setFullName("Kumar, Ankit");

        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));
        when(driveCriteriaSnapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(DRIVE_ID))
            .thenReturn(Optional.empty());
        when(applicationRepository.findAllDriveApplicants(
            eq(DRIVE_ID), eq(null), eq(null), eq(null), eq(null),
            eq(null), eq(null), eq(null), any(), anyBoolean()
        )).thenReturn(List.of(application));
        when(studentProfileRepository.findByUser_IdIn(List.of(STUDENT_ID))).thenReturn(List.of(profile));
        when(academicRecordRepository.findByStudentProfile_User_IdIn(List.of(STUDENT_ID))).thenReturn(List.of(academicRecord));

        StringWriter writer = new StringWriter();
        service.exportApplicantsCsv(DRIVE_ID, null, null, null, null, writer);

        String csvOutput = writer.toString();
        // Commons CSV properly quotes fields containing commas and quotes
        assertTrue(csvOutput.contains("\"Lead Architect, \"\"Cloud & AI\"\"\""));
        assertTrue(csvOutput.contains("\"Kumar, Ankit\""));
    }
}
