package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationIssueResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ReconciliationSummaryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ResolveIssueRequest;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.entity.SchedulingReconciliationIssue;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.SchedulingReconciliationIssueRepository;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("T44: Scheduling Reconciliation & Failed-Work Review Tests")
class SchedulingReconciliationServiceTest {

    @Mock
    private SchedulingReconciliationIssueRepository issueRepository;

    @Mock
    private InterviewSessionRepository sessionRepository;

    @Mock
    private InterviewAllocationRepository allocationRepository;

    @Mock
    private DriveRoundRepository roundRepository;

    @Mock
    private DriveRoundResultRepository roundResultRepository;

    @Mock
    private SchedulingAllocationService allocationService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SchedulingReconciliationService reconciliationService;

    private User student;
    private DriveDraft drive;
    private DriveRound round;
    private InterviewRoom room;
    private InterviewAllocation allocation;
    private InterviewSession session;

    @BeforeEach
    void setUp() {
        reconciliationService = new SchedulingReconciliationService(
            issueRepository,
            sessionRepository,
            allocationRepository,
            roundRepository,
            roundResultRepository,
            allocationService,
            eventPublisher
        );

        student = new User();
        student.setId(10L);
        student.setEmail("student10@kit.ac.in");
        student.setAccountState("APPROVED");

        drive = new DriveDraft();
        drive.setId(100L);
        drive.setTitle("TechCorp Campus Drive");

        round = new DriveRound();
        round.setId(200L);
        round.setRoundSequence(1);
        round.setName("Round 1: Technical Interview");
        round.setDrive(drive);

        room = new InterviewRoom();
        room.setId(300L);
        room.setName("Interview Room A");

        allocation = new InterviewAllocation();
        allocation.setId(400L);
        allocation.setDrive(drive);
        allocation.setRound(round);
        allocation.setStudent(student);
        allocation.setRoom(room);
        allocation.setStatus("SCHEDULED");
        allocation.setPublished(true);

        session = new InterviewSession(allocation, drive, round, student, null, null, room);
        session.setId(500L);
    }

    @Test
    @DisplayName("Healthy scheduling state produces no reconciliation issues")
    void testHealthyStateProducesNoIssues() {
        when(sessionRepository.findAll()).thenReturn(List.of(session));
        when(allocationRepository.findAll()).thenReturn(List.of(allocation));
        when(issueRepository.countByStatus(SchedulingReconciliationIssue.STATUS_OPEN)).thenReturn(0L);
        when(issueRepository.countByStatus(SchedulingReconciliationIssue.STATUS_RESOLVED)).thenReturn(0L);

        ReconciliationSummaryResponse summary = reconciliationService.runReconciliation(90);

        assertEquals(0, summary.newlyDetectedCount(), "No issues should be detected in healthy state");
        verify(issueRepository, never()).save(any());
    }

    @Test
    @DisplayName("Detects stale in-progress session running longer than threshold")
    void testDetectsStaleInProgressSession() {
        session.setState(InterviewSession.STATE_IN_PROGRESS);
        session.setStartedAt(LocalDateTime.now().minusMinutes(120)); // Started 2 hours ago

        when(sessionRepository.findAll()).thenReturn(List.of(session));
        when(allocationRepository.findAll()).thenReturn(Collections.emptyList());
        when(issueRepository.existsByIssueTypeAndSessionIdAndStatus(eq(SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS), eq(500L), eq("OPEN")))
            .thenReturn(false);
        when(issueRepository.countByStatus(anyString())).thenReturn(1L);

        ReconciliationSummaryResponse summary = reconciliationService.runReconciliation(90);

        assertEquals(1, summary.newlyDetectedCount(), "Should detect 1 stale session");
        verify(issueRepository, times(1)).save(argThat(issue ->
            SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS.equals(issue.getIssueType()) &&
            Long.valueOf(500L).equals(issue.getSessionId()) &&
            SchedulingReconciliationIssue.SEVERITY_CRITICAL.equals(issue.getSeverity())
        ));
    }

    @Test
    @DisplayName("Detects orphan session where linked allocation was cancelled")
    void testDetectsOrphanSession() {
        allocation.setStatus("CANCELLED");
        session.setState(InterviewSession.STATE_WAITING);

        when(sessionRepository.findAll()).thenReturn(List.of(session));
        when(allocationRepository.findAll()).thenReturn(Collections.emptyList());
        when(issueRepository.existsByIssueTypeAndSessionIdAndStatus(eq(SchedulingReconciliationIssue.TYPE_ORPHAN_SESSION), eq(500L), eq("OPEN")))
            .thenReturn(false);

        ReconciliationSummaryResponse summary = reconciliationService.runReconciliation(90);

        assertEquals(1, summary.newlyDetectedCount(), "Should detect 1 orphan session");
        verify(issueRepository, times(1)).save(argThat(issue ->
            SchedulingReconciliationIssue.TYPE_ORPHAN_SESSION.equals(issue.getIssueType()) &&
            Long.valueOf(500L).equals(issue.getSessionId())
        ));
    }

    @Test
    @DisplayName("Detects schedule with deactivated participant")
    void testDetectsScheduleWithDeactivatedParticipant() {
        student.setAccountState("DEACTIVATED");

        when(sessionRepository.findAll()).thenReturn(Collections.emptyList());
        when(allocationRepository.findAll()).thenReturn(List.of(allocation));
        when(issueRepository.existsByIssueTypeAndAllocationIdAndStatus(eq(SchedulingReconciliationIssue.TYPE_INVALID_PARTICIPANT), eq(400L), eq("OPEN")))
            .thenReturn(false);

        ReconciliationSummaryResponse summary = reconciliationService.runReconciliation(90);

        assertEquals(1, summary.newlyDetectedCount(), "Should detect invalid participant schedule");
        verify(issueRepository, times(1)).save(argThat(issue ->
            SchedulingReconciliationIssue.TYPE_INVALID_PARTICIPANT.equals(issue.getIssueType()) &&
            Long.valueOf(400L).equals(issue.getAllocationId())
        ));
    }

    @Test
    @DisplayName("Reconciliation scanning is idempotent and does not create duplicate OPEN issues")
    void testReconciliationIdempotency() {
        session.setState(InterviewSession.STATE_IN_PROGRESS);
        session.setStartedAt(LocalDateTime.now().minusMinutes(100));

        when(sessionRepository.findAll()).thenReturn(List.of(session));
        when(allocationRepository.findAll()).thenReturn(Collections.emptyList());
        // Simulating that an open issue was already recorded
        when(issueRepository.existsByIssueTypeAndSessionIdAndStatus(eq(SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS), eq(500L), eq("OPEN")))
            .thenReturn(true);

        ReconciliationSummaryResponse summary = reconciliationService.runReconciliation(90);

        assertEquals(0, summary.newlyDetectedCount(), "Should not create duplicate issue if already OPEN");
        verify(issueRepository, never()).save(any());
    }

    @Test
    @DisplayName("TPO can resolve stale session by FORCE_COMPLETE_SESSION with audit logging")
    void testResolveStaleSessionWithForceComplete() {
        SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
        issue.setId(1L);
        issue.setIssueType(SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS);
        issue.setSessionId(500L);
        issue.setStatus(SchedulingReconciliationIssue.STATUS_OPEN);

        session.setState(InterviewSession.STATE_IN_PROGRESS);

        when(issueRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(issue));
        when(sessionRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(session));
        when(issueRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResolveIssueRequest request = new ResolveIssueRequest(
            "FORCE_COMPLETE_SESSION",
            "Interview completed in person, panelist forgot to click complete button"
        );

        ReconciliationIssueResponse response = reconciliationService.resolveIssue(1L, request, "tpo@kit.ac.in");

        assertEquals(SchedulingReconciliationIssue.STATUS_RESOLVED, response.status());
        assertEquals("FORCE_COMPLETE_SESSION", response.resolutionAction());
        assertEquals("tpo@kit.ac.in", response.resolvedBy());
        assertNotNull(response.resolvedAt());

        // Verify session was transitioned to COMPLETED
        assertEquals(InterviewSession.STATE_COMPLETED, session.getState());
        assertNotNull(session.getCompletedAt());
        assertTrue(session.getNotes().contains("REPAIRED by tpo@kit.ac.in"));

        // Verify zero interactions with round results
        verifyNoInteractions(roundResultRepository);
    }

    @Test
    @DisplayName("TPO can resolve stale session by MARK_SESSION_ABSENT")
    void testResolveStaleSessionWithMarkAbsent() {
        SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
        issue.setId(2L);
        issue.setIssueType(SchedulingReconciliationIssue.TYPE_STALE_IN_PROGRESS);
        issue.setSessionId(500L);
        issue.setStatus(SchedulingReconciliationIssue.STATUS_OPEN);

        session.setState(InterviewSession.STATE_IN_PROGRESS);

        when(issueRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(issue));
        when(sessionRepository.findByIdForUpdate(500L)).thenReturn(Optional.of(session));
        when(issueRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResolveIssueRequest request = new ResolveIssueRequest(
            "MARK_SESSION_ABSENT",
            "Student never showed up to interview room"
        );

        ReconciliationIssueResponse response = reconciliationService.resolveIssue(2L, request, "tpo@kit.ac.in");

        assertEquals(SchedulingReconciliationIssue.STATUS_RESOLVED, response.status());
        assertEquals("MARK_SESSION_ABSENT", response.resolutionAction());
        assertEquals(InterviewSession.STATE_ABSENT, session.getState());
        assertNotNull(session.getAbsentAt());
    }

    @Test
    @DisplayName("TPO can resolve issue by DISMISS with reason")
    void testResolveIssueWithDismiss() {
        SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
        issue.setId(3L);
        issue.setStatus(SchedulingReconciliationIssue.STATUS_OPEN);

        when(issueRepository.findByIdForUpdate(3L)).thenReturn(Optional.of(issue));
        when(issueRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ResolveIssueRequest request = new ResolveIssueRequest(
            "DISMISS",
            "False positive verified with interviewer"
        );

        ReconciliationIssueResponse response = reconciliationService.resolveIssue(3L, request, "tpo@kit.ac.in");

        assertEquals(SchedulingReconciliationIssue.STATUS_DISMISSED, response.status());
        assertEquals("DISMISSED", response.resolutionAction());
        assertEquals("tpo@kit.ac.in", response.resolvedBy());
    }

    @Test
    @DisplayName("Reject repair on already resolved issue")
    void testRejectAlreadyResolvedIssue() {
        SchedulingReconciliationIssue issue = new SchedulingReconciliationIssue();
        issue.setId(4L);
        issue.setStatus(SchedulingReconciliationIssue.STATUS_RESOLVED);

        when(issueRepository.findByIdForUpdate(4L)).thenReturn(Optional.of(issue));

        ResolveIssueRequest request = new ResolveIssueRequest(
            "DISMISS",
            "Trying again"
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            reconciliationService.resolveIssue(4L, request, "tpo@kit.ac.in")
        );
        assertTrue(ex.getMessage().contains("already RESOLVED"));
    }
}
