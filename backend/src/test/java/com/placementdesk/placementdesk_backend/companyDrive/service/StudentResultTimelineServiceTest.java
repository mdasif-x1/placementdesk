package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentRoundTimelineItem;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StudentResultTimelineServiceTest {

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
    @Mock
    private DriveRoundRepository driveRoundRepository;
    @Mock
    private DriveRoundResultRepository driveRoundResultRepository;

    private DriveApplicationService service;

    private User student;
    private User otherStudent;
    private DriveDraft drive;
    private DriveApplication application;

    @BeforeEach
    void setUp() {
        service = new DriveApplicationService(
            driveEligibilityService,
            applicationRepository,
            driveDraftRepository,
            snapshotRepository,
            userRepository,
            studentResumeService,
            auditLogRepository,
            driveRoundRepository,
            driveRoundResultRepository
        );

        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        student = new User();
        student.setId(10L);
        student.setEmail("student@test.com");
        student.setRole(studentRole);

        otherStudent = new User();
        otherStudent.setId(99L);
        otherStudent.setEmail("attacker@test.com");
        otherStudent.setRole(studentRole);

        drive = new DriveDraft();
        drive.setId(100L);
        drive.setTitle("Software Engineer 2027");
        drive.setRole("Backend Developer");
        drive.setLocation("Bangalore");
        drive.setStatus("IN_PROGRESS");

        application = new DriveApplication();
        application.setId(1001L);
        application.setDrive(drive);
        application.setStudent(student);
        application.setStatus("SHORTLISTED");
        application.setAppliedAt(LocalDateTime.now().minusDays(5));
        application.setCriteriaVersion(1);
        application.setAcademicVersion(1L);
        application.setResumeVersionId(5L);
    }

    @Test
    @DisplayName("T29: Student timeline returns published rounds with clear copy and scores for owner")
    void studentTimeline_ReturnsPublishedRoundsForOwner() {
        DriveRound round1 = new DriveRound(drive, 1, "Online Coding Test", "ONLINE_TEST", "DSA Assessment", "NONE");
        round1.setId(501L);
        round1.setResultsPublished(true);
        round1.setPublishedAt(LocalDateTime.now().minusDays(2));

        DriveRoundResult result1 = new DriveRoundResult(round1, student, "QUALIFIED", "95/100", "Top performer", null);

        DriveRound round2 = new DriveRound(drive, 2, "Technical Interview", "TECHNICAL_INTERVIEW", "System Design", "QUALIFIED_PREVIOUS_ROUND");
        round2.setId(502L);
        round2.setResultsPublished(true);
        round2.setPublishedAt(LocalDateTime.now().minusDays(1));

        DriveRoundResult result2 = new DriveRoundResult(round2, student, "QUALIFIED", "88/100", "Strong fundamentals", null);

        when(userRepository.findByEmail("student@test.com")).thenReturn(Optional.of(student));
        when(applicationRepository.findById(1001L)).thenReturn(Optional.of(application));
        when(auditLogRepository.findByApplication_IdOrderByCreatedAtAsc(1001L)).thenReturn(List.of());
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(round1, round2));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(501L, 10L)).thenReturn(Optional.of(result1));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(502L, 10L)).thenReturn(Optional.of(result2));

        DriveApplicationTimelineResponse response = service.getStudentApplicationTimeline(1001L, "student@test.com");

        assertNotNull(response);
        assertEquals(1001L, response.applicationId());
        assertEquals("Backend Developer", response.role());
        assertEquals("Bangalore", response.location());
        assertEquals(2, response.rounds().size());

        StudentRoundTimelineItem item1 = response.rounds().get(0);
        assertEquals("Online Coding Test", item1.roundName());
        assertEquals(1, item1.roundSequence());
        assertTrue(item1.resultsPublished());
        assertEquals("QUALIFIED", item1.studentResultStatus());
        assertEquals("95/100", item1.studentScore());
        assertEquals("Qualified for next round", item1.displayCopy());
        assertTrue(item1.nextStepAdvice().contains("Round 2"));

        StudentRoundTimelineItem item2 = response.rounds().get(1);
        assertEquals("Technical Interview", item2.roundName());
        assertEquals(2, item2.roundSequence());
        assertTrue(item2.resultsPublished());
        assertEquals("QUALIFIED", item2.studentResultStatus());
        assertEquals("88/100", item2.studentScore());
        assertEquals("Qualified for next round", item2.displayCopy());
        assertTrue(item2.nextStepAdvice().contains("cleared all rounds") || item2.nextStepAdvice().contains("qualified all rounds"));
    }

    @Test
    @DisplayName("T29 Security: Draft round results and private scores MUST NOT leak before official publication")
    void studentTimeline_MasksDraftRoundResults() {
        DriveRound round1 = new DriveRound(drive, 1, "Technical Interview", "TECHNICAL_INTERVIEW", "Live Coding", "NONE");
        round1.setId(501L);
        round1.setResultsPublished(false); // DRAFT / UNPUBLISHED
        round1.setStatus("IN_PROGRESS");

        // TPO has entered a draft rejection or score internally, but has NOT published
        DriveRoundResult draftResult = new DriveRoundResult(round1, student, "REJECTED", "42/100", "Lacks concurrency knowledge", null);

        when(userRepository.findByEmail("student@test.com")).thenReturn(Optional.of(student));
        when(applicationRepository.findById(1001L)).thenReturn(Optional.of(application));
        when(auditLogRepository.findByApplication_IdOrderByCreatedAtAsc(1001L)).thenReturn(List.of());
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(round1));

        DriveApplicationTimelineResponse response = service.getStudentApplicationTimeline(1001L, "student@test.com");

        assertNotNull(response);
        assertEquals(1, response.rounds().size());
        StudentRoundTimelineItem item = response.rounds().get(0);

        assertFalse(item.resultsPublished());
        assertNull(item.publishedAt());
        // Must be masked to PENDING and null score
        assertEquals("PENDING", item.studentResultStatus());
        assertNull(item.studentScore());
        assertEquals("Result pending", item.displayCopy());
        assertTrue(item.nextStepAdvice().contains("in progress") || item.nextStepAdvice().contains("published once finalized"));
    }

    @Test
    @DisplayName("T29 Security: Rejected student MUST NOT see later-round schedules")
    void studentTimeline_RejectedStudentCannotSeeLaterRounds() {
        DriveRound round1 = new DriveRound(drive, 1, "Screening Test", "ONLINE_TEST", "Aptitude", "NONE");
        round1.setId(501L);
        round1.setResultsPublished(true);
        round1.setPublishedAt(LocalDateTime.now().minusDays(3));

        DriveRoundResult result1 = new DriveRoundResult(round1, student, "REJECTED", "30/100", "Below cutoff", null);

        DriveRound round2 = new DriveRound(drive, 2, "Technical Interview", "TECHNICAL_INTERVIEW", "Internal details", "QUALIFIED_PREVIOUS_ROUND");
        round2.setId(502L);

        DriveRound round3 = new DriveRound(drive, 3, "HR Interview", "HR_INTERVIEW", "Executive discussion", "QUALIFIED_PREVIOUS_ROUND");
        round3.setId(503L);

        when(userRepository.findByEmail("student@test.com")).thenReturn(Optional.of(student));
        when(applicationRepository.findById(1001L)).thenReturn(Optional.of(application));
        when(auditLogRepository.findByApplication_IdOrderByCreatedAtAsc(1001L)).thenReturn(List.of());
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(round1, round2, round3));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(501L, 10L)).thenReturn(Optional.of(result1));

        DriveApplicationTimelineResponse response = service.getStudentApplicationTimeline(1001L, "student@test.com");

        assertNotNull(response);
        // Only Round 1 is visible; Round 2 and Round 3 must be completely excluded!
        assertEquals(1, response.rounds().size());
        StudentRoundTimelineItem item = response.rounds().get(0);
        assertEquals("Screening Test", item.roundName());
        assertEquals("REJECTED", item.studentResultStatus());
        assertEquals("Not selected", item.displayCopy());

        // Verify that neither round2 nor round3 was ever added
        boolean hasRound2 = response.rounds().stream().anyMatch(r -> r.roundSequence() == 2);
        boolean hasRound3 = response.rounds().stream().anyMatch(r -> r.roundSequence() == 3);
        assertFalse(hasRound2, "Round 2 schedule must NOT be disclosed to rejected student");
        assertFalse(hasRound3, "Round 3 schedule must NOT be disclosed to rejected student");
    }

    @Test
    @DisplayName("T29 Security: Non-owner student access to another student's application is denied")
    void studentTimeline_DeniesAccessToNonOwner() {
        when(userRepository.findByEmail("attacker@test.com")).thenReturn(Optional.of(otherStudent));
        when(applicationRepository.findById(1001L)).thenReturn(Optional.of(application));

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.getStudentApplicationTimeline(1001L, "attacker@test.com")
        );

        assertEquals("Application not found", ex.getMessage());
        verify(driveRoundRepository, never()).findByDrive_IdOrderByRoundSequenceAsc(any());
    }

    @Test
    @DisplayName("T29 UX: Clear user-facing copy for pending and on-hold evaluations")
    void studentTimeline_PendingAndOnHoldCopy() {
        DriveRound round1 = new DriveRound(drive, 1, "Technical Round", "TECHNICAL_INTERVIEW", "Coding", "NONE");
        round1.setId(501L);
        round1.setResultsPublished(true);
        round1.setPublishedAt(LocalDateTime.now().minusHours(1));

        DriveRoundResult resultOnHold = new DriveRoundResult(round1, student, "ON_HOLD", null, "Panel deliberation", null);

        when(userRepository.findByEmail("student@test.com")).thenReturn(Optional.of(student));
        when(applicationRepository.findById(1001L)).thenReturn(Optional.of(application));
        when(auditLogRepository.findByApplication_IdOrderByCreatedAtAsc(1001L)).thenReturn(List.of());
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(round1));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(501L, 10L)).thenReturn(Optional.of(resultOnHold));

        DriveApplicationTimelineResponse response = service.getStudentApplicationTimeline(1001L, "student@test.com");

        assertNotNull(response);
        assertEquals(1, response.rounds().size());
        StudentRoundTimelineItem item = response.rounds().get(0);
        assertEquals("Result pending", item.displayCopy());
        assertTrue(item.nextStepAdvice().contains("hold"));
    }
}
