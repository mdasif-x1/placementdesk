package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CreateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundParticipantResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.*;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository;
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
    private StudentProfileRepository studentProfileRepository;

    @Mock
    private AcademicRecordRepository academicRecordRepository;

    @Mock
    private UserRepository userRepository;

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
}
