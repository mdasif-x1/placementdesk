package com.placementdesk.placementdesk_backend.scheduling.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.scheduling.dto.InterviewSessionResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PlacementBoardResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlacementDayBoardServiceTest {

    @Mock
    private InterviewSessionRepository sessionRepository;

    @Mock
    private InterviewAllocationRepository allocationRepository;

    @Mock
    private DriveRoundRepository driveRoundRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    @InjectMocks
    private PlacementDayBoardService boardService;

    private User student;
    private DriveDraft drive;
    private DriveRound round;
    private InterviewRoom room;
    private InterviewPanel panel;
    private InterviewPanelMember member;
    private InterviewAllocation allocation;
    private InterviewSession session;
    private StudentProfile profile;

    @BeforeEach
    void setUp() {
        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        student = new User();
        student.setId(101L);
        student.setEmail("candidate@kit.ac.in");
        student.setRole(studentRole);

        drive = new DriveDraft();
        drive.setId(1L);
        drive.setTitle("Tech Mahindra Campus Drive");

        round = new DriveRound();
        round.setId(10L);
        round.setDrive(drive);
        round.setRoundSequence(1);
        round.setName("Technical Round");

        room = new InterviewRoom();
        room.setId(21L);
        room.setName("Room 201");
        room.setBuilding("Block B");
        room.setCapacity(2);
        room.setActive(true);

        panel = new InterviewPanel();
        panel.setId(31L);
        panel.setName("Tech Panel 1");
        panel.setActive(true);

        member = new InterviewPanelMember();
        member.setId(41L);
        member.setPanel(panel);
        member.setName("Prof. Alan Turing");
        member.setEmail("turing@kit.ac.in");
        member.setRoleTitle("Panel Lead");
        member.setActive(true);

        allocation = new InterviewAllocation(
            drive, round, null, student, panel, member, room,
            LocalDateTime.of(2026, 11, 20, 10, 0),
            LocalDateTime.of(2026, 11, 20, 11, 0),
            "Notes",
            null
        );
        allocation.setId(1001L);
        allocation.setPublished(true);

        session = new InterviewSession(allocation, drive, round, student, panel, member, room);
        session.setId(5001L);
        session.setState(InterviewSession.STATE_SCHEDULED);

        profile = new StudentProfile();
        profile.setId(201L);
        profile.setUser(student);
        profile.setFullName("Alan Turing Junior");
        profile.setRollNumber("2026-CS-042");
        profile.setBranch("CSE");
    }

    @Test
    @DisplayName("T42: syncPublishedAllocationsToSessions initializes sessions for published allocations")
    void testSyncPublishedAllocations() {
        when(allocationRepository.findScheduledByRoundIdWithDetails(10L)).thenReturn(List.of(allocation));
        when(sessionRepository.existsByAllocation_Id(1001L)).thenReturn(false);

        boardService.syncPublishedAllocationsToSessions(10L);

        verify(sessionRepository).save(any(InterviewSession.class));
    }

    @Test
    @DisplayName("T42: Valid lifecycle progression: SCHEDULED -> CHECKED_IN -> WAITING -> IN_PROGRESS -> COMPLETED")
    void testFullHappyPathSessionTransitions() {
        when(sessionRepository.findByIdForUpdate(5001L)).thenReturn(Optional.of(session));
        when(sessionRepository.save(any(InterviewSession.class))).thenAnswer(i -> i.getArgument(0));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile));

        // 1. Check in
        InterviewSessionResponse resCheckIn = boardService.transitionSession(5001L, "CHECK_IN", "Arrived at Block B", "tpo@kit.ac.in");
        assertThat(resCheckIn.state()).isEqualTo(InterviewSession.STATE_CHECKED_IN);
        assertThat(session.getCheckedInAt()).isNotNull();

        // 2. Wait
        InterviewSessionResponse resWait = boardService.transitionSession(5001L, "WAIT", "Waiting outside Room 201", "tpo@kit.ac.in");
        assertThat(resWait.state()).isEqualTo(InterviewSession.STATE_WAITING);
        assertThat(session.getWaitingAt()).isNotNull();

        // 3. Start
        InterviewSessionResponse resStart = boardService.transitionSession(5001L, "START", "Interview started", "tpo@kit.ac.in");
        assertThat(resStart.state()).isEqualTo(InterviewSession.STATE_IN_PROGRESS);
        assertThat(session.getStartedAt()).isNotNull();

        // 4. Complete
        InterviewSessionResponse resComplete = boardService.transitionSession(5001L, "COMPLETE", "Interview ended cleanly", "tpo@kit.ac.in");
        assertThat(resComplete.state()).isEqualTo(InterviewSession.STATE_COMPLETED);
        assertThat(session.getCompletedAt()).isNotNull();
    }

    @Test
    @DisplayName("T42: Mark absent and re-admit candidate override lifecycle")
    void testAbsentAndReCheckIn() {
        when(sessionRepository.findByIdForUpdate(5001L)).thenReturn(Optional.of(session));
        when(sessionRepository.save(any(InterviewSession.class))).thenAnswer(i -> i.getArgument(0));
        when(studentProfileRepository.findByUser_Id(101L)).thenReturn(Optional.of(profile));

        // Mark absent from SCHEDULED
        InterviewSessionResponse resAbsent = boardService.transitionSession(5001L, "MARK_ABSENT", "Did not arrive for slot", "tpo@kit.ac.in");
        assertThat(resAbsent.state()).isEqualTo(InterviewSession.STATE_ABSENT);
        assertThat(session.getAbsentAt()).isNotNull();

        // Late arrival override: RE_CHECK_IN
        InterviewSessionResponse resReCheckIn = boardService.transitionSession(5001L, "RE_CHECK_IN", "Student arrived late with bus delay", "tpo@kit.ac.in");
        assertThat(resReCheckIn.state()).isEqualTo(InterviewSession.STATE_CHECKED_IN);
        assertThat(session.getAbsentAt()).isNull();
        assertThat(session.getCheckedInAt()).isNotNull();
    }

    @Test
    @DisplayName("T42: Invalid state transitions are strictly rejected with IllegalArgumentException")
    void testInvalidStateTransitions() {
        when(sessionRepository.findByIdForUpdate(5001L)).thenReturn(Optional.of(session));

        // 1. Direct START from SCHEDULED without check-in
        assertThatThrownBy(() -> boardService.transitionSession(5001L, "START", null, "tpo@kit.ac.in"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Cannot start interview: Session is currently in state 'SCHEDULED'");

        // 2. Direct COMPLETE from SCHEDULED
        assertThatThrownBy(() -> boardService.transitionSession(5001L, "COMPLETE", null, "tpo@kit.ac.in"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Cannot complete interview: Session is currently in state 'SCHEDULED'");

        // 3. Unknown action
        assertThatThrownBy(() -> boardService.transitionSession(5001L, "TELEPORT", null, "tpo@kit.ac.in"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Unknown or unsupported placement-day board action");

        // 4. Cannot mark completed interview absent
        session.setState(InterviewSession.STATE_COMPLETED);
        assertThatThrownBy(() -> boardService.transitionSession(5001L, "MARK_ABSENT", null, "tpo@kit.ac.in"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Cannot mark completed interview as absent");
    }

    @Test
    @DisplayName("T42: getBoard aggregates statistics and filtered session list accurately")
    void testGetBoardWithFiltersAndStats() {
        when(driveRoundRepository.findById(10L)).thenReturn(Optional.of(round));
        when(allocationRepository.findScheduledByRoundIdWithDetails(10L)).thenReturn(List.of(allocation));
        when(sessionRepository.existsByAllocation_Id(1001L)).thenReturn(true);
        when(sessionRepository.findBoardSessionsWithFilters(10L, 31L, 21L)).thenReturn(List.of(session));
        when(studentProfileRepository.findByUser_IdIn(Set.of(101L))).thenReturn(List.of(profile));

        PlacementBoardResponse board = boardService.getBoard(10L, 31L, 21L);

        assertThat(board).isNotNull();
        assertThat(board.roundId()).isEqualTo(10L);
        assertThat(board.totalCount()).isEqualTo(1);
        assertThat(board.scheduledCount()).isEqualTo(1);
        assertThat(board.checkedInCount()).isZero();
        assertThat(board.sessions()).hasSize(1);

        InterviewSessionResponse s = board.sessions().get(0);
        assertThat(s.studentName()).isEqualTo("Alan Turing Junior");
        assertThat(s.studentRollNumber()).isEqualTo("2026-CS-042");
        assertThat(s.roomName()).isEqualTo("Room 201");
        assertThat(s.panelName()).isEqualTo("Tech Panel 1");
    }
}
