package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
    private UserRepository userRepository;
    @Mock
    private StudentResumeService studentResumeService;

    private DriveApplicationService service;
    private User student;
    private DriveDraft drive;

    @BeforeEach
    void setUp() {
        service = new DriveApplicationService(
            driveEligibilityService,
            applicationRepository,
            driveDraftRepository,
            userRepository,
            studentResumeService
        );

        student = new User();
        student.setId(STUDENT_USER_ID);
        student.setEmail(STUDENT_EMAIL);

        drive = new DriveDraft();
        drive.setId(DRIVE_ID);
        drive.setTitle("Software Engineer");
        drive.setStatus("PUBLISHED");
    }

    @Test
    void applyShouldSucceedAndSnapshotCriteriaAcademicAndResumeVersions() {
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
}
