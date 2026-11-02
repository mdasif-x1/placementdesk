package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentApplicationSummaryResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriveApplicationServiceTest {

    private static final Long DRIVE_ID = 100L;
    private static final String STUDENT_EMAIL = "student@example.com";
    private static final Long STUDENT_USER_ID = 42L;
    private static final Long ACTIVE_RESUME_ID = 77L;

    @Mock
    private DriveEligibilityService driveEligibilityService;
    @Mock
    private DriveApplicationRepository applicationRepository;
    @Mock
    private DriveDraftRepository driveDraftRepository;
    @Mock
    private DriveCriteriaSnapshotRepository snapshotRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private StudentResumeService studentResumeService;
    @Mock
    private DriveApplicationAuditLogRepository auditLogRepository;

    private DriveApplicationService service;
    private User student;
    private DriveDraft drive;

    @BeforeEach
    void setUp() {
        service = new DriveApplicationService(
            driveEligibilityService,
            applicationRepository,
            driveDraftRepository,
            snapshotRepository,
            userRepository,
            studentResumeService,
            auditLogRepository
        );

        Role studentRole = new Role();
        studentRole.setName("STUDENT");
        student = new User();
        student.setId(STUDENT_USER_ID);
        student.setEmail(STUDENT_EMAIL);
        student.setRole(studentRole);
        student.setAccountState(AccountState.APPROVED);

        drive = new DriveDraft();
        drive.setId(DRIVE_ID);
        drive.setTitle("Software Engineer");
        drive.setStatus("PUBLISHED");
    }

    @Test
    void applyShouldThrowIllegalStateExceptionWhenStudentAccountPendingApproval() {
        student.setAccountState(AccountState.PENDING_APPROVAL);
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );

        assertTrue(ex.getMessage().contains("pending placement office approval"));
        verify(driveEligibilityService, never()).evaluate(any(), any());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void applyShouldThrowIllegalStateExceptionWhenStudentAccountDeactivated() {
        student.setAccountState(AccountState.DEACTIVATED);
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );

        assertTrue(ex.getMessage().contains("pending placement office approval"));
        verify(driveEligibilityService, never()).evaluate(any(), any());
    }

    @Test
    void applyShouldSucceedAndSnapshotCriteriaAcademicAndResumeVersionsAndAuditLog() {
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(driveEligibilityService.evaluate(DRIVE_ID, STUDENT_EMAIL))
            .thenReturn(new DriveEligibilityResponse(
                DRIVE_ID,
                true,
                List.of(),
                2,   // criteriaVersion
                5L   // academicVersion
            ));
        when(applicationRepository.existsByDrive_IdAndStudent_Id(DRIVE_ID, STUDENT_USER_ID))
            .thenReturn(false);
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));
        when(studentResumeService.requireActiveResumeVersionIdForApplication(STUDENT_EMAIL))
            .thenReturn(ACTIVE_RESUME_ID);

        DriveApplication savedApplication = new DriveApplication();
        savedApplication.setId(1001L);
        savedApplication.setDrive(drive);
        savedApplication.setStudent(student);
        savedApplication.setCriteriaVersion(2);
        savedApplication.setAcademicVersion(5L);
        savedApplication.setResumeVersionId(ACTIVE_RESUME_ID);
        savedApplication.setStatus("SUBMITTED");

        when(applicationRepository.save(any(DriveApplication.class))).thenReturn(savedApplication);

        DriveApplicationResponse response = service.apply(DRIVE_ID, STUDENT_EMAIL);

        assertNotNull(response);
        assertEquals(1001L, response.applicationId());
        assertEquals(DRIVE_ID, response.driveId());
        assertEquals("SUBMITTED", response.status());
        assertEquals(2, response.criteriaVersion());
        assertEquals(5L, response.academicVersion());
        assertEquals(ACTIVE_RESUME_ID, response.resumeVersionId());

        ArgumentCaptor<DriveApplication> captor = ArgumentCaptor.forClass(DriveApplication.class);
        verify(applicationRepository).save(captor.capture());
        DriveApplication captured = captor.getValue();
        assertEquals(DRIVE_ID, captured.getDrive().getId());
        assertEquals(STUDENT_USER_ID, captured.getStudent().getId());
        assertEquals(2, captured.getCriteriaVersion());
        assertEquals(5L, captured.getAcademicVersion());
        assertEquals(ACTIVE_RESUME_ID, captured.getResumeVersionId());
        assertEquals("SUBMITTED", captured.getStatus());

        ArgumentCaptor<DriveApplicationAuditLog> auditCaptor =
            ArgumentCaptor.forClass(DriveApplicationAuditLog.class);
        verify(auditLogRepository).save(auditCaptor.capture());
        DriveApplicationAuditLog auditLog = auditCaptor.getValue();
        assertEquals("APPLIED", auditLog.getEventType());
        assertEquals("SUBMITTED", auditLog.getToStatus());
        assertNull(auditLog.getFromStatus());
        assertEquals(student, auditLog.getActor());
    }

    @Test
    void applyShouldRejectWhenDriveIdOrStudentEmailNullOrBlank() {
        IllegalArgumentException ex1 = assertThrows(
            IllegalArgumentException.class,
            () -> service.apply(null, STUDENT_EMAIL)
        );
        assertEquals("Drive ID is required", ex1.getMessage());

        IllegalArgumentException ex2 = assertThrows(
            IllegalArgumentException.class,
            () -> service.apply(DRIVE_ID, "   ")
        );
        assertEquals("Student email is required", ex2.getMessage());
    }

    @Test
    void applyShouldRejectWhenStudentAccountNotFound() {
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );
        assertEquals("Student account not found", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void applyShouldRejectWhenStudentIsNotEligible() {
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(driveEligibilityService.evaluate(DRIVE_ID, STUDENT_EMAIL))
            .thenReturn(new DriveEligibilityResponse(
                DRIVE_ID,
                false,
                List.of("CGPA_LOW", "DEADLINE_PASSED"),
                1,
                1L
            ));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );
        assertTrue(ex.getMessage().contains("You are not eligible to apply"));
        assertTrue(ex.getMessage().contains("CGPA_LOW"));
        assertTrue(ex.getMessage().contains("DEADLINE_PASSED"));
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void applyShouldRejectWhenDuplicateApplicationExists() {
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(driveEligibilityService.evaluate(DRIVE_ID, STUDENT_EMAIL))
            .thenReturn(new DriveEligibilityResponse(
                DRIVE_ID,
                true,
                List.of(),
                1,
                1L
            ));
        when(applicationRepository.existsByDrive_IdAndStudent_Id(DRIVE_ID, STUDENT_USER_ID))
            .thenReturn(true);

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );
        assertEquals("You have already applied to this drive", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void applyShouldRejectWhenDriveNotFound() {
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(driveEligibilityService.evaluate(DRIVE_ID, STUDENT_EMAIL))
            .thenReturn(new DriveEligibilityResponse(
                DRIVE_ID,
                true,
                List.of(),
                1,
                1L
            ));
        when(applicationRepository.existsByDrive_IdAndStudent_Id(DRIVE_ID, STUDENT_USER_ID))
            .thenReturn(false);
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );
        assertEquals("Drive not found", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void applyShouldRejectWhenActiveResumeIsMissing() {
        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(driveEligibilityService.evaluate(DRIVE_ID, STUDENT_EMAIL))
            .thenReturn(new DriveEligibilityResponse(
                DRIVE_ID,
                true,
                List.of(),
                1,
                1L
            ));
        when(applicationRepository.existsByDrive_IdAndStudent_Id(DRIVE_ID, STUDENT_USER_ID))
            .thenReturn(false);
        when(driveDraftRepository.findById(DRIVE_ID)).thenReturn(Optional.of(drive));
        when(studentResumeService.requireActiveResumeVersionIdForApplication(STUDENT_EMAIL))
            .thenThrow(new IllegalStateException("Select a resume before applying"));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.apply(DRIVE_ID, STUDENT_EMAIL)
        );
        assertEquals("Select a resume before applying", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void withdrawShouldSucceedWhenWithinAllowedWindow() {
        Long appId = 500L;
        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setDrive(drive);
        app.setStudent(student);
        app.setStatus("SUBMITTED");
        app.setCriteriaVersion(1);
        app.setAcademicVersion(1L);
        app.setResumeVersionId(ACTIVE_RESUME_ID);

        DriveCriteriaSnapshot snapshot = new DriveCriteriaSnapshot(
            drive, 1, "2026", "CSE", null, null, LocalDateTime.now().plusDays(2), student
        );

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));
        when(snapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(DRIVE_ID))
            .thenReturn(Optional.of(snapshot));
        when(applicationRepository.save(any(DriveApplication.class))).thenAnswer(i -> i.getArgument(0));

        DriveApplicationResponse response = service.withdraw(appId, STUDENT_EMAIL, "Need to focus on exams");

        assertNotNull(response);
        assertEquals("WITHDRAWN", response.status());
        assertEquals("Need to focus on exams", app.getWithdrawalReason());
        assertNotNull(app.getWithdrawnAt());

        ArgumentCaptor<DriveApplicationAuditLog> auditCaptor =
            ArgumentCaptor.forClass(DriveApplicationAuditLog.class);
        verify(auditLogRepository).save(auditCaptor.capture());
        DriveApplicationAuditLog audit = auditCaptor.getValue();
        assertEquals("WITHDRAWN", audit.getEventType());
        assertEquals("SUBMITTED", audit.getFromStatus());
        assertEquals("WITHDRAWN", audit.getToStatus());
        assertEquals("Need to focus on exams", audit.getReason());
        assertEquals(student, audit.getActor());
    }

    @Test
    void withdrawShouldRejectWhenDeadlineHasPassed() {
        Long appId = 500L;
        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setDrive(drive);
        app.setStudent(student);
        app.setStatus("SUBMITTED");

        DriveCriteriaSnapshot snapshot = new DriveCriteriaSnapshot(
            drive, 1, "2026", "CSE", null, null, LocalDateTime.now().minusHours(1), student
        );

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));
        when(snapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(DRIVE_ID))
            .thenReturn(Optional.of(snapshot));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.withdraw(appId, STUDENT_EMAIL, "Late withdrawal")
        );
        assertEquals("Withdrawal deadline has passed for this drive", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void withdrawShouldRejectWhenDriveStatusDisallowsIt() {
        Long appId = 500L;
        drive.setStatus("CLOSED");
        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setDrive(drive);
        app.setStudent(student);
        app.setStatus("SUBMITTED");

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.withdraw(appId, STUDENT_EMAIL, null)
        );
        assertEquals("Withdrawal is not allowed when drive status is CLOSED", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void withdrawShouldRejectWhenApplicationStatusIsNotSubmitted() {
        Long appId = 500L;
        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setDrive(drive);
        app.setStudent(student);
        app.setStatus("UNDER_REVIEW");

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> service.withdraw(appId, STUDENT_EMAIL, null)
        );
        assertEquals("Application cannot be withdrawn in its current status: UNDER_REVIEW", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void withdrawShouldRejectCrossStudentAccess() {
        Long appId = 500L;
        User otherStudent = new User();
        otherStudent.setId(999L);
        otherStudent.setEmail("other@example.com");

        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setDrive(drive);
        app.setStudent(otherStudent);
        app.setStatus("SUBMITTED");

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.withdraw(appId, STUDENT_EMAIL, null)
        );
        assertEquals("Application not found", ex.getMessage());
        verify(applicationRepository, never()).save(any());
    }

    @Test
    void withdrawShouldRejectWhenReasonExceeds500Characters() {
        Long appId = 500L;
        String longReason = "A".repeat(501);

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.withdraw(appId, STUDENT_EMAIL, longReason)
        );
        assertEquals("Withdrawal reason must not exceed 500 characters", ex.getMessage());
    }

    @Test
    void getStudentApplicationsShouldReturnSummariesWithCanWithdrawFlag() {
        DriveApplication app1 = new DriveApplication();
        app1.setId(1L);
        app1.setDrive(drive);
        app1.setStudent(student);
        app1.setStatus("SUBMITTED");
        app1.setAppliedAt(LocalDateTime.now().minusDays(1));

        DriveCriteriaSnapshot snapshot = new DriveCriteriaSnapshot(
            drive, 1, "2026", "CSE", null, null, LocalDateTime.now().plusDays(3), student
        );

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findByStudent_IdOrderByAppliedAtDesc(STUDENT_USER_ID))
            .thenReturn(List.of(app1));
        when(snapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(DRIVE_ID))
            .thenReturn(Optional.of(snapshot));

        List<StudentApplicationSummaryResponse> list = service.getStudentApplications(STUDENT_EMAIL);

        assertEquals(1, list.size());
        StudentApplicationSummaryResponse item = list.get(0);
        assertEquals(1L, item.applicationId());
        assertEquals("SUBMITTED", item.applicationStatus());
        assertTrue(item.canWithdraw());
    }

    @Test
    void getStudentApplicationTimelineShouldReturnEventsForOwner() {
        Long appId = 1L;
        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setDrive(drive);
        app.setStudent(student);
        app.setStatus("SUBMITTED");

        DriveApplicationAuditLog log = new DriveApplicationAuditLog();
        log.setId(10L);
        log.setApplication(app);
        log.setActor(student);
        log.setEventType("APPLIED");
        log.setToStatus("SUBMITTED");
        log.setCreatedAt(LocalDateTime.now());

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));
        when(auditLogRepository.findByApplication_IdOrderByCreatedAtAsc(appId))
            .thenReturn(List.of(log));

        DriveApplicationTimelineResponse timeline = service.getStudentApplicationTimeline(appId, STUDENT_EMAIL);

        assertNotNull(timeline);
        assertEquals(appId, timeline.applicationId());
        assertEquals(1, timeline.events().size());
        assertEquals("APPLIED", timeline.events().get(0).eventType());
    }

    @Test
    void getStudentApplicationTimelineShouldRejectNonOwner() {
        Long appId = 1L;
        User other = new User();
        other.setId(99L);
        DriveApplication app = new DriveApplication();
        app.setId(appId);
        app.setStudent(other);

        when(userRepository.findByEmail(STUDENT_EMAIL)).thenReturn(Optional.of(student));
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.getStudentApplicationTimeline(appId, STUDENT_EMAIL)
        );
        assertEquals("Application not found", ex.getMessage());
    }
}
