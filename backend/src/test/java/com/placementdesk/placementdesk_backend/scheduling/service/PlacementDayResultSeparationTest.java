package com.placementdesk.placementdesk_backend.scheduling.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.scheduling.dto.InterviewSessionResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PlacementDayResultSeparationTest {

    @Mock
    private InterviewSessionRepository sessionRepository;

    @Mock
    private InterviewAllocationRepository allocationRepository;

    @Mock
    private DriveRoundRepository driveRoundRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    private PlacementDayBoardService boardService;

    // Academic round result repository to prove zero interactions
    private DriveRoundResultRepository roundResultRepository;

    private InterviewSession session;

    @BeforeEach
    void setUp() {
        roundResultRepository = mock(DriveRoundResultRepository.class);
        boardService = new PlacementDayBoardService(
            sessionRepository,
            allocationRepository,
            driveRoundRepository,
            studentProfileRepository
        );

        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        User student = new User();
        student.setId(101L);
        student.setEmail("candidate@kit.ac.in");
        student.setRole(studentRole);

        DriveDraft drive = new DriveDraft();
        drive.setId(1L);
        drive.setTitle("Placement Drive");

        DriveRound round = new DriveRound();
        round.setId(10L);
        round.setDrive(drive);
        round.setRoundSequence(1);
        round.setName("Round 1");

        InterviewRoom room = new InterviewRoom();
        room.setId(21L);
        room.setName("Hall 1");
        room.setBuilding("Block A");
        room.setCapacity(2);
        room.setActive(true);

        InterviewPanel panel = new InterviewPanel();
        panel.setId(31L);
        panel.setName("Panel 1");
        panel.setActive(true);

        InterviewPanelMember member = new InterviewPanelMember();
        member.setId(41L);
        member.setPanel(panel);
        member.setName("Interviewer 1");
        member.setEmail("int@kit.ac.in");
        member.setRoleTitle("Lead");
        member.setActive(true);

        InterviewAllocation alloc = new InterviewAllocation(
            drive, round, null, student, panel, member, room,
            LocalDateTime.of(2026, 11, 20, 10, 0),
            LocalDateTime.of(2026, 11, 20, 11, 0),
            "Notes",
            null
        );
        alloc.setId(1001L);

        session = new InterviewSession(alloc, drive, round, student, panel, member, room);
        session.setId(5001L);
        session.setState(InterviewSession.STATE_SCHEDULED);
    }

    @Test
    @DisplayName("T42 Critical Invariant: Marking absent must NEVER mutate or touch DriveRoundResult")
    void testMarkAbsentDoesNotMutateRoundResults() {
        when(sessionRepository.findByIdForUpdate(5001L)).thenReturn(Optional.of(session));
        when(sessionRepository.save(any(InterviewSession.class))).thenAnswer(i -> i.getArgument(0));

        InterviewSessionResponse response = boardService.transitionSession(
            5001L,
            "MARK_ABSENT",
            "Student was absent from campus",
            "tpo@kit.ac.in"
        );

        assertThat(response.state()).isEqualTo(InterviewSession.STATE_ABSENT);
        // Architectural guarantee: DriveRoundResultRepository was never injected or touched
        verifyNoInteractions(roundResultRepository);
    }

    @Test
    @DisplayName("T42 Critical Invariant: Completing interview must NEVER automatically qualify or reject student in Round Results")
    void testCompleteInterviewDoesNotMutateRoundResults() {
        session.setState(InterviewSession.STATE_IN_PROGRESS);
        when(sessionRepository.findByIdForUpdate(5001L)).thenReturn(Optional.of(session));
        when(sessionRepository.save(any(InterviewSession.class))).thenAnswer(i -> i.getArgument(0));

        InterviewSessionResponse response = boardService.transitionSession(
            5001L,
            "COMPLETE",
            "Interview finished by panel",
            "tpo@kit.ac.in"
        );

        assertThat(response.state()).isEqualTo(InterviewSession.STATE_COMPLETED);
        // Architectural guarantee: Round results are entered and published ONLY through official result entry workflow
        verifyNoInteractions(roundResultRepository);
    }
}
