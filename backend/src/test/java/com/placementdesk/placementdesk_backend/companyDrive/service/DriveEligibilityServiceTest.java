package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.dto.VerifiedAcademicEligibilityResponse;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityReasonCode;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveEligibilityResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.shared.constant.AccountState;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriveEligibilityServiceTest {

    private static final String EMAIL = "student@example.com";

    @Mock
    private AcademicVerificationService academicVerificationService;
    @Mock
    private StudentProfileService studentProfileService;
    @Mock
    private StudentResumeService studentResumeService;
    @Mock
    private DriveDraftRepository driveDraftRepository;
    @Mock
    private DriveCriteriaSnapshotRepository criteriaSnapshotRepository;

    private DriveEligibilityService service;
    private DriveDraft drive;
    private ProfileResponse profile;
    private VerifiedAcademicEligibilityResponse academic;

    @BeforeEach
    void setUp() {
        service = new DriveEligibilityService(
            academicVerificationService,
            studentProfileService,
            studentResumeService,
            driveDraftRepository,
            criteriaSnapshotRepository
        );

        drive = new DriveDraft();
        drive.setId(1L);
        drive.setStatus("PUBLISHED");
        drive.setApplicationDeadline(LocalDateTime.now().plusDays(5));

        profile = profile("CSE", "2027");
        academic = academic("8.00", 0);

        DriveCriteriaSnapshot snapshot = new DriveCriteriaSnapshot(
            drive,
            1,
            "2027",
            "[\"cse\"]",
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().plusDays(5),
            new User()
        );

        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));
        when(criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(1L))
            .thenReturn(Optional.of(snapshot));
        when(studentProfileService.getProfileByStudentEmail(EMAIL))
            .thenAnswer(invocation -> profile);
        when(studentProfileService.isProfileComplete(EMAIL))
            .thenReturn(true);
        when(academicVerificationService
            .requireVerifiedAcademicForEligibility(EMAIL))
            .thenAnswer(invocation -> academic);
        when(studentResumeService
            .requireActiveResumeVersionIdForApplication(EMAIL))
            .thenReturn(1L);
    }

    @Test
    void matchingBatchShouldBeEligible() {
        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertTrue(result.eligible());
        assertFalse(result.reasonCodes().contains("BATCH_NOT_ALLOWED"));
    }

    @Test
    void differentBatchShouldBeRejected() {
        profile = profile("CSE", "2028");

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains("BATCH_NOT_ALLOWED"));
    }

    @Test
    void batchComparisonShouldIgnoreCaseAndOuterWhitespace() {
        profile = profile("CSE", " 2027 ");

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertTrue(result.eligible());
        assertFalse(result.reasonCodes().contains("BATCH_NOT_ALLOWED"));
    }

    @Test
    void differentBranchShouldBeRejected() {
        profile = profile("ECE", "2027");

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains(
            DriveEligibilityReasonCode.BRANCH_NOT_ALLOWED.name()
        ));
    }

    @Test
    void matchingNewlineSeparatedBranchShouldBeEligible() {
        DriveCriteriaSnapshot newlineSnapshot = new DriveCriteriaSnapshot(
            drive,
            1,
            "2027",
            "CSE\nECE",
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().plusDays(5),
            new User()
        );

        when(criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(1L))
            .thenReturn(Optional.of(newlineSnapshot));

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertTrue(result.eligible());
        assertFalse(result.reasonCodes().contains(
            DriveEligibilityReasonCode.BRANCH_NOT_ALLOWED.name()
        ));
    }

    @Test
    void differentBranchWithNewlineSeparatedSnapshotShouldBeRejected() {
        DriveCriteriaSnapshot newlineSnapshot = new DriveCriteriaSnapshot(
            drive,
            1,
            "2027",
            "CSE\nECE",
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().plusDays(5),
            new User()
        );

        when(criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(1L))
            .thenReturn(Optional.of(newlineSnapshot));

        profile = profile("ME", "2027");

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains(
            DriveEligibilityReasonCode.BRANCH_NOT_ALLOWED.name()
        ));
    }

    @Test
    void lowCgpaShouldBeRejected() {
        academic = academic("6.50", 0);

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains(
            DriveEligibilityReasonCode.CGPA_LOW.name()
        ));
    }

    @Test
    void excessBacklogsShouldBeRejected() {
        academic = academic("8.00", 1);

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains(
            DriveEligibilityReasonCode.BACKLOG_LIMIT.name()
        ));
    }

    @Test
    void pendingAccountShouldBeFlaggedAsAccountPendingApproval() {
        UserRepository userRepository = org.mockito.Mockito.mock(UserRepository.class);
        User student = new User();
        student.setEmail(EMAIL);
        student.setAccountState(AccountState.PENDING_APPROVAL);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(student));

        DriveEligibilityService serviceWithUserRepo = new DriveEligibilityService(
            academicVerificationService,
            studentProfileService,
            studentResumeService,
            driveDraftRepository,
            criteriaSnapshotRepository,
            userRepository
        );

        DriveEligibilityResponse result = serviceWithUserRepo.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains(
            DriveEligibilityReasonCode.ACCOUNT_PENDING_APPROVAL.name()
        ));
    }

    @Test
    void approvedAccountShouldPassAccountStateCheck() {
        UserRepository userRepository = org.mockito.Mockito.mock(UserRepository.class);
        User student = new User();
        student.setEmail(EMAIL);
        student.setAccountState(AccountState.APPROVED);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(student));

        DriveEligibilityService serviceWithUserRepo = new DriveEligibilityService(
            academicVerificationService,
            studentProfileService,
            studentResumeService,
            driveDraftRepository,
            criteriaSnapshotRepository,
            userRepository
        );

        DriveEligibilityResponse result = serviceWithUserRepo.evaluate(1L, EMAIL);

        assertTrue(result.eligible());
        assertFalse(result.reasonCodes().contains(
            DriveEligibilityReasonCode.ACCOUNT_PENDING_APPROVAL.name()
        ));
    }

    @Test
    void closedDriveShouldNotBeEligible() {
        drive.setStatus("CLOSED");

        DriveEligibilityResponse result = service.evaluate(1L, EMAIL);

        assertFalse(result.eligible());
        assertTrue(result.reasonCodes().contains(
            DriveEligibilityReasonCode.DRIVE_NOT_OPEN.name()
        ));
    }

    private ProfileResponse profile(String branch, String batch) {
        return new ProfileResponse(
            1L, "Test Student", "KIT001", branch, batch, null,
            Set.of(), null, null, null, null, 100, List.of(),
            List.of(), List.of(), List.of()
        );
    }

    private VerifiedAcademicEligibilityResponse academic(
        String cgpa,
        int backlogs
    ) {
        return new VerifiedAcademicEligibilityResponse(
            1L, 1L, new BigDecimal("90"), new BigDecimal("90"),
            null, new BigDecimal(cgpa), backlogs, 0, LocalDateTime.now()
        );
    }
}
