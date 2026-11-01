package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.*;
import com.placementdesk.placementdesk_backend.companyDrive.entity.*;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultCorrectionRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveReviewWorkItemRepository;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DriveRoundServiceTest {

    @Mock
    private DriveRoundRepository driveRoundRepository;

    @Mock
    private DriveRoundResultRepository driveRoundResultRepository;

    @Mock
    private DriveRoundAuditLogRepository auditLogRepository;

    @Mock
    private DriveDraftRepository driveDraftRepository;

    @Mock
    private DriveApplicationRepository driveApplicationRepository;

    @Mock
    private com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository driveApplicationAuditLogRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    @Mock
    private AcademicRecordRepository academicRecordRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private JobQueueService jobQueueService;

    @Mock
    private DriveRoundResultCorrectionRepository driveRoundResultCorrectionRepository;

    @Mock
    private DriveReviewWorkItemRepository driveReviewWorkItemRepository;

    @InjectMocks
    private DriveRoundService driveRoundService;

    private DriveDraft testDrive;
    private User testUser;
    private StudentProfile testProfile;

    @BeforeEach
    void setUp() {
        testDrive = new DriveDraft();
        testDrive.setId(100L);
        testDrive.setTitle("Software Engineer");
        testDrive.setStatus("PUBLISHED");

        Role role = new Role();
        role.setName("STUDENT");

        testUser = new User();
        testUser.setId(50L);
        testUser.setEmail("student@test.com");
        testUser.setRole(role);

        testProfile = new StudentProfile();
        testProfile.setId(20L);
        testProfile.setUser(testUser);
        testProfile.setRollNumber("CS2026-01");
        testProfile.setFullName("Alice Smith");
        testProfile.setBranch("Computer Science");
        testProfile.setBatch("2026");
    }

    @Test
    @DisplayName("Create round succeeds with valid unique sequence")
    void createRound_Success() {
        CreateRoundRequest request = new CreateRoundRequest(
                1, "Online Coding Assessment", "ONLINE_TEST", "90 mins coding test"
        );

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.existsByDrive_IdAndRoundSequence(100L, 1)).thenReturn(false);
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));

        DriveRound savedRound = new DriveRound(
                testDrive, 1, "Online Coding Assessment", "ONLINE_TEST", "90 mins coding test", "PREREQUISITE_NONE"
        );
        savedRound.setId(1L);
        when(driveRoundRepository.save(any(DriveRound.class))).thenReturn(savedRound);

        DriveRoundResponse response = driveRoundService.createRound(100L, request, "tpo@test.com");

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.roundSequence()).isEqualTo(1);
        assertThat(response.name()).isEqualTo("Online Coding Assessment");
        verify(auditLogRepository).save(any(DriveRoundAuditLog.class));
    }

    @Test
    @DisplayName("Create round fails with 400 when duplicate sequence exists")
    void createRound_DuplicateSequence_ThrowsIllegalArgumentException() {
        CreateRoundRequest request = new CreateRoundRequest(
                1, "Online Coding Assessment", "ONLINE_TEST", "90 mins coding test"
        );

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.existsByDrive_IdAndRoundSequence(100L, 1)).thenReturn(true);

        assertThatThrownBy(() -> driveRoundService.createRound(100L, request, "tpo@test.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists for this drive");

        verify(driveRoundRepository, never()).save(any());
    }

    @Test
    @DisplayName("Round 1 participants are derived from submitted applications")
    void getRoundParticipants_RoundOne_DerivesFromApplications() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Online Assessment", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round1));

        DriveApplication application = new DriveApplication();
        application.setId(10L);
        application.setStudent(testUser);
        application.setDrive(testDrive);
        application.setStatus("SUBMITTED");

        when(driveApplicationRepository.findByDrive_IdAndStatusNot(100L, "WITHDRAWN"))
                .thenReturn(List.of(application));
        when(driveRoundResultRepository.findByRound_Id(1L)).thenReturn(Collections.emptyList());
        when(studentProfileRepository.findByUser_IdIn(List.of(50L))).thenReturn(List.of(testProfile));

        AcademicRecord record = new AcademicRecord();
        record.setStudentProfile(testProfile);
        record.setCgpa(new BigDecimal("8.75"));
        when(academicRecordRepository.findByStudentProfile_User_IdIn(List.of(50L))).thenReturn(List.of(record));

        List<RoundParticipantResponse> participants = driveRoundService.getParticipantsForRound(100L, 1L);

        assertThat(participants).hasSize(1);
        assertThat(participants.get(0).studentId()).isEqualTo(50L);
        assertThat(participants.get(0).fullName()).isEqualTo("Alice Smith");
        assertThat(participants.get(0).cgpa()).isEqualTo(new BigDecimal("8.75"));
        assertThat(participants.get(0).qualificationStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("Round 2 participants strictly include only qualified students from Round 1")
    void getRoundParticipants_RoundTwo_DerivesOnlyFromQualifiedPrecedingRound() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Online Assessment", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);
        round1.setResultsPublished(true);

        DriveRound round2 = new DriveRound(
                testDrive, 2, "Technical Interview", "TECHNICAL_INTERVIEW", "Tech", "QUALIFIED_PREVIOUS_ROUND"
        );
        round2.setId(2L);

        when(driveRoundRepository.findByIdAndDrive_Id(2L, 100L)).thenReturn(Optional.of(round2));
        when(driveRoundRepository.findByDrive_IdAndRoundSequence(100L, 1)).thenReturn(Optional.of(round1));

        DriveRoundResult qualifiedResult = new DriveRoundResult(
                round1, testUser, "QUALIFIED", "90", "Passed", null
        );
        qualifiedResult.setId(5L);

        when(driveRoundResultRepository.findByRound_IdAndStatus(1L, "QUALIFIED"))
                .thenReturn(List.of(qualifiedResult));
        when(driveRoundResultRepository.findByRound_Id(2L)).thenReturn(Collections.emptyList());

        DriveApplication application = new DriveApplication();
        application.setId(10L);
        application.setStudent(testUser);
        application.setDrive(testDrive);
        application.setStatus("SUBMITTED");
        when(driveApplicationRepository.findByDrive_IdAndStatusNot(100L, "WITHDRAWN"))
                .thenReturn(List.of(application));

        when(studentProfileRepository.findByUser_IdIn(List.of(50L))).thenReturn(List.of(testProfile));

        List<RoundParticipantResponse> participants = driveRoundService.getParticipantsForRound(100L, 2L);

        assertThat(participants).hasSize(1);
        assertThat(participants.get(0).studentId()).isEqualTo(50L);
        assertThat(participants.get(0).fullName()).isEqualTo("Alice Smith");
        assertThat(participants.get(0).qualificationStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("Publish results fails if preceding round results are not published")
    void publishResults_PrecedingRoundUnpublished_ThrowsIllegalStateException() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);
        round1.setResultsPublished(false);

        DriveRound round2 = new DriveRound(
                testDrive, 2, "Round 2", "TECHNICAL_INTERVIEW", "Tech", "QUALIFIED_PREVIOUS_ROUND"
        );
        round2.setId(2L);
        round2.setResultsPublished(false);

        when(driveRoundRepository.findByIdAndDrive_Id(2L, 100L)).thenReturn(Optional.of(round2));
        when(driveRoundRepository.findByDrive_IdAndRoundSequence(100L, 1)).thenReturn(Optional.of(round1));

        assertThatThrownBy(() -> driveRoundService.publishRoundResults(100L, 2L, "tpo@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("before Round 1 results are published");

        verify(driveRoundRepository, never()).save(round2);
    }

    @Test
    @DisplayName("Updating sequence fails when results have already been published")
    void updateRound_ResultsAlreadyPublished_BlocksEdit() {
        DriveRound round = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round.setId(1L);
        round.setResultsPublished(true);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));

        UpdateRoundRequest request = new UpdateRoundRequest("Modified Round", "ONLINE_TEST", "Updated");

        assertThatThrownBy(() -> driveRoundService.updateRound(100L, 1L, request, "tpo@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Published result ke baad unsafe round edit blocked ho");
    }

    @Test
    @DisplayName("Deleting round fails when results have already been published")
    void deleteRound_ResultsAlreadyPublished_ThrowsIllegalStateException() {
        DriveRound round = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round.setId(1L);
        round.setResultsPublished(true);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));

        assertThatThrownBy(() -> driveRoundService.deleteRound(100L, 1L, "tpo@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot delete round after results have been recorded or published");

        verify(driveRoundRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Record round results successfully records student result")
    void recordResults_Success() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);
        round1.setResultsPublished(false);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round1));
        when(driveRoundResultRepository.findByRound_Id(1L)).thenReturn(new ArrayList<>());
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(userRepository.findById(50L)).thenReturn(Optional.of(testUser));

        DriveApplication application = new DriveApplication();
        application.setId(10L);
        application.setStudent(testUser);
        application.setDrive(testDrive);
        application.setStatus("SUBMITTED");
        when(driveApplicationRepository.findByDrive_IdAndStatusNot(100L, "WITHDRAWN"))
                .thenReturn(List.of(application));
        when(studentProfileRepository.findByUser_IdIn(List.of(50L))).thenReturn(List.of(testProfile));

        RecordRoundResultRequest item = new RecordRoundResultRequest(50L, "QUALIFIED", "95", "Excellent coding performance");

        driveRoundService.recordResults(100L, 1L, List.of(item), "tpo@test.com");

        verify(driveRoundResultRepository).save(any(DriveRoundResult.class));
        verify(auditLogRepository).save(any(DriveRoundAuditLog.class));
    }

    @Test
    @DisplayName("getRoundPreview calculates accurate status distributions and generates warnings for unevaluated students")
    void getRoundPreview_CalculatesAccurateDistributionAndWarnings() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round1));

        DriveApplication application1 = new DriveApplication();
        application1.setId(10L);
        application1.setStudent(testUser);
        application1.setDrive(testDrive);
        application1.setStatus("SUBMITTED");

        User student2 = new User();
        student2.setId(51L);
        student2.setEmail("student2@test.com");

        DriveApplication application2 = new DriveApplication();
        application2.setId(11L);
        application2.setStudent(student2);
        application2.setDrive(testDrive);
        application2.setStatus("SUBMITTED");

        when(driveApplicationRepository.findByDrive_IdAndStatusNot(100L, "WITHDRAWN"))
                .thenReturn(List.of(application1, application2));

        when(driveRoundResultRepository.countByRound_IdAndStatus(1L, "QUALIFIED")).thenReturn(1L);
        when(driveRoundResultRepository.countByRound_IdAndStatus(1L, "REJECTED")).thenReturn(0L);
        when(driveRoundResultRepository.countByRound_IdAndStatus(1L, "ON_HOLD")).thenReturn(0L);
        when(driveRoundResultRepository.countByRound_IdAndStatus(1L, "ATTENDED")).thenReturn(0L);
        when(driveRoundResultRepository.countByRound_IdAndStatus(1L, "ABSENT")).thenReturn(0L);
        when(driveRoundResultRepository.countByRound_IdAndStatus(1L, "PENDING")).thenReturn(1L);

        RoundPreviewResponse preview = driveRoundService.getRoundPreview(100L, 1L);

        assertThat(preview.roundId()).isEqualTo(1L);
        assertThat(preview.roundSequence()).isEqualTo(1);
        assertThat(preview.totalParticipants()).isEqualTo(2);
        assertThat(preview.evaluatedCount()).isEqualTo(1);
        assertThat(preview.unevaluatedCount()).isEqualTo(1);
        assertThat(preview.shortlistedCount()).isEqualTo(1);
        assertThat(preview.rejectedCount()).isEqualTo(0);
        assertThat(preview.warnings()).hasSize(1);
        assertThat(preview.warnings().get(0)).contains("1 participant(s) still have unevaluated or PENDING status");
    }

    @Test
    @DisplayName("publishRoundResults publishes round and schedules email notifications after commit")
    void publishRoundResults_Success_EnqueuesNotificationsAfterCommit() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);
        round1.setResultsPublished(false);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveRoundResultRepository.countByRound_Id(1L)).thenReturn(1L);

        DriveRoundResult result = new DriveRoundResult(round1, testUser, "QUALIFIED", "95", "Selected", null);
        when(driveRoundResultRepository.findByRound_Id(1L)).thenReturn(List.of(result));
        when(driveRoundRepository.save(any(DriveRound.class))).thenAnswer(i -> i.getArgument(0));

        DriveRoundResponse response = driveRoundService.publishRoundResults(100L, 1L, "tpo@test.com");

        assertThat(response.resultsPublished()).isTrue();
        assertThat(response.status()).isEqualTo("COMPLETED");
        verify(jobQueueService).enqueueAfterCommit(eq("EMAIL"), anyString(), any());
        verify(auditLogRepository).save(any(DriveRoundAuditLog.class));
    }

    @Test
    @DisplayName("OptimisticLockException during publish propagates for GlobalExceptionHandler conflict resolution")
    void publishRoundResults_OptimisticLocking_ThrowsOptimisticLockException() {
        DriveRound round1 = new DriveRound(
                testDrive, 1, "Round 1", "ONLINE_TEST", "DSA", "PREREQUISITE_NONE"
        );
        round1.setId(1L);
        round1.setResultsPublished(false);

        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round1));
        when(driveRoundResultRepository.countByRound_Id(1L)).thenReturn(1L);

        when(driveRoundRepository.save(any(DriveRound.class)))
                .thenThrow(new jakarta.persistence.OptimisticLockException("Concurrent modification detected"));

        assertThatThrownBy(() -> driveRoundService.publishRoundResults(100L, 1L, "tpo@test.com"))
                .isInstanceOf(jakarta.persistence.OptimisticLockException.class)
                .hasMessageContaining("Concurrent modification detected");
    }

    @Test
    @DisplayName("T33: Valid result correction creates historical version, mutates active result, recalculates app status, and notifies student")
    void correctResult_Success() {
        DriveRound round = new DriveRound(testDrive, 1, "Technical Round", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round.setId(1L);
        round.setResultsPublished(true);

        DriveRoundResult result = new DriveRoundResult(round, testUser, "QUALIFIED", "85", "Good", testUser);
        result.setId(10L);
        result.setVersion(1);

        DriveApplication app = new DriveApplication();
        app.setId(500L);
        app.setDrive(testDrive);
        app.setStudent(testUser);
        app.setStatus("SHORTLISTED");

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveRoundResultRepository.findById(10L)).thenReturn(Optional.of(result));
        when(driveApplicationRepository.findByDrive_IdAndStudent_Id(100L, 50L)).thenReturn(Optional.of(app));
        when(driveRoundRepository.findByDrive_IdAndRoundSequenceGreaterThanOrderByRoundSequenceAsc(100L, 1))
                .thenReturn(List.of());
        when(studentProfileRepository.findByUser_Id(50L)).thenReturn(Optional.of(testProfile));

        CorrectRoundResultRequest request = new CorrectRoundResultRequest(
                "REJECTED",
                "45",
                "Score re-evaluated after moderation review",
                1
        );

        ResultCorrectionResponse response = driveRoundService.correctResult(100L, 1L, 10L, request, "tpo@test.com");

        assertThat(response).isNotNull();
        assertThat(response.oldStatus()).isEqualTo("QUALIFIED");
        assertThat(response.newStatus()).isEqualTo("REJECTED");
        assertThat(response.oldScore()).isEqualTo("85");
        assertThat(response.newScore()).isEqualTo("45");
        assertThat(response.versionNumber()).isEqualTo(2);
        assertThat(response.reason()).isEqualTo("Score re-evaluated after moderation review");

        // Verify active result updated
        assertThat(result.getStatus()).isEqualTo("REJECTED");
        assertThat(result.getScore()).isEqualTo("45");
        assertThat(result.isCorrected()).isTrue();

        // Verify historical snapshot saved (Previous published result physically delete na ho)
        verify(driveRoundResultCorrectionRepository).save(any(DriveRoundResultCorrection.class));

        // Verify application status recalculated
        assertThat(app.getStatus()).isEqualTo("REJECTED");
        verify(driveApplicationRepository).save(app);
        verify(driveApplicationAuditLogRepository).save(any(DriveApplicationAuditLog.class));

        // Verify notification enqueued strictly for affected candidate
        verify(jobQueueService).enqueueAfterCommit(eq("EMAIL"), contains("student@test.com"), any());
    }

    @Test
    @DisplayName("T33: Correction reason is mandatory and must be at least 5 characters")
    void correctResult_BlankReason_ThrowsException() {
        DriveRound round = new DriveRound(testDrive, 1, "Technical Round", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round.setId(1L);
        round.setResultsPublished(true);

        DriveRoundResult result = new DriveRoundResult(round, testUser, "QUALIFIED", "85", "Good", testUser);
        result.setId(10L);

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveRoundResultRepository.findById(10L)).thenReturn(Optional.of(result));

        CorrectRoundResultRequest request = new CorrectRoundResultRequest("REJECTED", "40", "   ", 1);

        assertThatThrownBy(() -> driveRoundService.correctResult(100L, 1L, 10L, request, "tpo@test.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Correction reason is mandatory");
    }

    @Test
    @DisplayName("T33: Changing result to the same status is rejected")
    void correctResult_SameStatus_ThrowsException() {
        DriveRound round = new DriveRound(testDrive, 1, "Technical Round", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round.setId(1L);
        round.setResultsPublished(true);

        DriveRoundResult result = new DriveRoundResult(round, testUser, "QUALIFIED", "85", "Good", testUser);
        result.setId(10L);

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveRoundResultRepository.findById(10L)).thenReturn(Optional.of(result));

        CorrectRoundResultRequest request = new CorrectRoundResultRequest("QUALIFIED", "85", "Mistake entered", 1);

        assertThatThrownBy(() -> driveRoundService.correctResult(100L, 1L, 10L, request, "tpo@test.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be different from current status");
    }

    @Test
    @DisplayName("T33: Stale expectedVersion is rejected to prevent concurrent overwrite")
    void correctResult_StaleVersion_ThrowsException() {
        DriveRound round = new DriveRound(testDrive, 1, "Technical Round", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round.setId(1L);
        round.setResultsPublished(true);

        DriveRoundResult result = new DriveRoundResult(round, testUser, "QUALIFIED", "85", "Good", testUser);
        result.setId(10L);
        result.setVersion(2);

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveRoundResultRepository.findById(10L)).thenReturn(Optional.of(result));

        CorrectRoundResultRequest request = new CorrectRoundResultRequest("REJECTED", "45", "Correction reason", 1);

        assertThatThrownBy(() -> driveRoundService.correctResult(100L, 1L, 10L, request, "tpo@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Stale result version");
    }

    @Test
    @DisplayName("T33: Cannot correct unpublished round results")
    void correctResult_UnpublishedRound_ThrowsException() {
        DriveRound round = new DriveRound(testDrive, 1, "Technical Round", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round.setId(1L);
        round.setResultsPublished(false);

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round));

        CorrectRoundResultRequest request = new CorrectRoundResultRequest("REJECTED", "45", "Correction reason", 1);

        assertThatThrownBy(() -> driveRoundService.correctResult(100L, 1L, 10L, request, "tpo@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot correct results for an unpublished round");
    }

    @Test
    @DisplayName("T34: Earlier round rejection flags existing downstream round result in review work queue without deletion")
    void correctResult_Cascade_FlagsDownstreamRoundsInReviewQueue() {
        DriveRound round1 = new DriveRound(testDrive, 1, "Round 1", "ONLINE_TEST", null, "PREREQUISITE_NONE");
        round1.setId(1L);
        round1.setResultsPublished(true);

        DriveRound round2 = new DriveRound(testDrive, 2, "Round 2", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round2.setId(2L);
        round2.setResultsPublished(false);

        DriveRoundResult result1 = new DriveRoundResult(round1, testUser, "QUALIFIED", "90", "Good", testUser);
        result1.setId(10L);

        DriveRoundResult result2 = new DriveRoundResult(round2, testUser, "ATTENDED", "70", "Pending", testUser);
        result2.setId(20L);

        DriveApplication app = new DriveApplication();
        app.setId(500L);
        app.setDrive(testDrive);
        app.setStudent(testUser);
        app.setStatus("SHORTLISTED");

        when(driveDraftRepository.findById(100L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByIdAndDrive_Id(1L, 100L)).thenReturn(Optional.of(round1));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveRoundResultRepository.findById(10L)).thenReturn(Optional.of(result1));
        when(driveApplicationRepository.findByDrive_IdAndStudent_Id(100L, 50L)).thenReturn(Optional.of(app));
        when(driveRoundRepository.findByDrive_IdAndRoundSequenceGreaterThanOrderByRoundSequenceAsc(100L, 1))
                .thenReturn(List.of(round2));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(2L, 50L))
                .thenReturn(Optional.of(result2));
        when(driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(100L, 50L, "DOWNSTREAM_DISCREPANCY", "REQUIRES_REVIEW"))
                .thenReturn(false);
        when(studentProfileRepository.findByUser_Id(50L)).thenReturn(Optional.of(testProfile));

        CorrectRoundResultRequest request = new CorrectRoundResultRequest(
                "REJECTED",
                "35",
                "Plagiarism detected in Round 1 submission",
                1
        );

        driveRoundService.correctResult(100L, 1L, 10L, request, "tpo@test.com");

        // Verify review work item was created for downstream dependency
        verify(driveReviewWorkItemRepository).save(argThat(item ->
                "DOWNSTREAM_DISCREPANCY".equals(item.getIssueType()) &&
                "REQUIRES_REVIEW".equals(item.getStatus()) &&
                item.getDownstreamRound().getId().equals(2L)
        ));

        // Verify downstream round result was NOT deleted
        verify(driveRoundResultRepository, never()).delete(any());
        verify(driveRoundResultRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("T34: TPO can resolve an item in the review queue")
    void resolveReviewItem_Success() {
        DriveReviewWorkItem item = new DriveReviewWorkItem(
                testDrive, null, null, testUser, null, "DOWNSTREAM_DISCREPANCY", "Discrepancy reason"
        );
        item.setId(99L);
        item.setStatus("REQUIRES_REVIEW");

        when(driveReviewWorkItemRepository.findById(99L)).thenReturn(Optional.of(item));
        when(userRepository.findByEmail("tpo@test.com")).thenReturn(Optional.of(testUser));
        when(driveReviewWorkItemRepository.save(any(DriveReviewWorkItem.class))).thenAnswer(inv -> inv.getArgument(0));
        when(studentProfileRepository.findByUser_Id(50L)).thenReturn(Optional.of(testProfile));

        ResolveReviewItemRequest request = new ResolveReviewItemRequest("RESOLVED", "Reviewed and confirmed");

        ReviewWorkItemResponse response = driveRoundService.resolveReviewItem(99L, request, "tpo@test.com");

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("RESOLVED");
        assertThat(response.resolutionNotes()).isEqualTo("Reviewed and confirmed");
        assertThat(item.getResolvedAt()).isNotNull();
    }
}
