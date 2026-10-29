package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.UpdateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAvailabilitySlotRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelMemberRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewRoomRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchedulingAllocationServiceTest {

    @Autowired
    private SchedulingAllocationService allocationService;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DriveDraftRepository driveDraftRepository;

    @Autowired
    private DriveRoundRepository driveRoundRepository;

    @Autowired
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private DriveRoundResultRepository roundResultRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StudentProfileRepository profileRepository;

    @Autowired
    private InterviewRoomRepository roomRepository;

    @Autowired
    private InterviewPanelRepository panelRepository;

    @Autowired
    private InterviewPanelMemberRepository panelMemberRepository;

    @Autowired
    private InterviewAvailabilitySlotRepository availabilitySlotRepository;

    private User tpoUser;
    private User student1;
    private User student2;
    private DriveDraft testDrive;
    private DriveRound round1;
    private DriveRound round2;
    private DriveApplication app1;
    private DriveApplication app2;
    private InterviewRoom testRoom;
    private InterviewRoom secondRoom;
    private InterviewPanel testPanel;
    private InterviewPanelMember testMember;

    @BeforeEach
    void setUp() {
        Role tpoRole = roleRepository.findByName("TPO")
            .orElseGet(() -> {
                Role r = new Role();
                r.setName("TPO");
                return roleRepository.save(r);
            });

        Role studentRole = roleRepository.findByName("STUDENT")
            .orElseGet(() -> {
                Role r = new Role();
                r.setName("STUDENT");
                return roleRepository.save(r);
            });

        long now = System.currentTimeMillis();

        tpoUser = new User();
        tpoUser.setEmail("tpo.alloc." + now + "@test.edu");
        tpoUser.setPasswordHash("hashed_pwd");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");
        tpoUser = userRepository.save(tpoUser);

        student1 = new User();
        student1.setEmail("student1.alloc." + now + "@test.edu");
        student1.setPasswordHash("hashed_pwd");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("student2.alloc." + now + "@test.edu");
        student2.setPasswordHash("hashed_pwd");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        StudentProfile p1 = new StudentProfile();
        p1.setUser(student1);
        p1.setFullName("Student One");
        p1.setRollNumber("ROLL-ONE-" + now);
        p1.setBranch("CSE");
        p1.setBatch("2026");
        p1.setProfileState(ProfileState.SUBMITTED);
        profileRepository.save(p1);

        StudentProfile p2 = new StudentProfile();
        p2.setUser(student2);
        p2.setFullName("Student Two");
        p2.setRollNumber("ROLL-TWO-" + now);
        p2.setBranch("ECE");
        p2.setBatch("2026");
        p2.setProfileState(ProfileState.SUBMITTED);
        profileRepository.save(p2);

        Company company = new Company();
        company.setName("Acme Tech " + now);
        company = companyRepository.save(company);

        testDrive = new DriveDraft();
        testDrive.setCompany(company);
        testDrive.setTitle("Campus Placement Drive " + now);
        testDrive.setStatus("IN_PROGRESS");
        testDrive.setEligibleBranches("[\"CSE\",\"ECE\"]");
        testDrive = driveDraftRepository.save(testDrive);

        round1 = new DriveRound();
        round1.setDrive(testDrive);
        round1.setRoundSequence(1);
        round1.setName("Round 1 - Technical");
        round1.setRoundType("TECHNICAL_INTERVIEW");
        round1.setResultsPublished(false);
        round1 = driveRoundRepository.save(round1);

        round2 = new DriveRound();
        round2.setDrive(testDrive);
        round2.setRoundSequence(2);
        round2.setName("Round 2 - HR");
        round2.setRoundType("HR_INTERVIEW");
        round2.setResultsPublished(false);
        round2 = driveRoundRepository.save(round2);

        app1 = new DriveApplication();
        app1.setDrive(testDrive);
        app1.setStudent(student1);
        app1.setStatus("APPLIED");
        app1.setCriteriaVersion(1);
        app1.setAcademicVersion(1L);
        app1 = applicationRepository.save(app1);

        app2 = new DriveApplication();
        app2.setDrive(testDrive);
        app2.setStudent(student2);
        app2.setStatus("APPLIED");
        app2.setCriteriaVersion(1);
        app2.setAcademicVersion(1L);
        app2 = applicationRepository.save(app2);

        testRoom = new InterviewRoom();
        testRoom.setName("Interview Room 101-" + now);
        testRoom.setBuilding("Academic Block");
        testRoom.setCapacity(2);
        testRoom.setActive(true);
        testRoom = roomRepository.save(testRoom);

        secondRoom = new InterviewRoom();
        secondRoom.setName("Interview Room 102-" + now);
        secondRoom.setBuilding("Academic Block");
        secondRoom.setCapacity(2);
        secondRoom.setActive(true);
        secondRoom = roomRepository.save(secondRoom);

        testPanel = new InterviewPanel();
        testPanel.setName("Panel Alpha-" + now);
        testPanel.setDrive(testDrive);
        testPanel.setRound(round1);
        testPanel.setActive(true);
        testPanel = panelRepository.save(testPanel);

        testMember = new InterviewPanelMember();
        testMember.setPanel(testPanel);
        testMember.setName("Dr. Robert Smith");
        testMember.setEmail("robert.smith." + now + "@tech.org");
        testMember.setActive(true);
        testMember = panelMemberRepository.save(testMember);

        // Register broad availability for interviewer: 09:00 to 18:00
        InterviewAvailabilitySlot slot = new InterviewAvailabilitySlot();
        slot.setPanelMember(testMember);
        slot.setStartTime(LocalDateTime.of(2026, 11, 10, 9, 0, 0));
        slot.setEndTime(LocalDateTime.of(2026, 11, 10, 18, 0, 0));
        slot.setActive(true);
        availabilitySlotRepository.save(slot);
    }

    @Test
    @DisplayName("Valid allocation inside registered availability succeeds and persists correctly")
    void validAllocation_Succeeds() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 10, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 10, 10, 45, 0);

        CreateAllocationRequest request = new CreateAllocationRequest(
            testDrive.getId(),
            round1.getId(),
            student1.getId(),
            testPanel.getId(),
            testMember.getId(),
            testRoom.getId(),
            start,
            end,
            "Technical round interview"
        );

        AllocationResponse response = allocationService.allocateInterviewWithRetry(request, tpoUser.getEmail());

        assertThat(response).isNotNull();
        assertThat(response.id()).isNotNull();
        assertThat(response.studentEmail()).isEqualTo(student1.getEmail());
        assertThat(response.roomName()).isEqualTo(testRoom.getName());
        assertThat(response.status()).isEqualTo("SCHEDULED");
        assertThat(response.startTime()).isEqualTo(start);
        assertThat(response.endTime()).isEqualTo(end);
    }

    @Test
    @DisplayName("Two overlapping allocations for the same room are rejected with ROOM_CONFLICT")
    void roomOverlap_ThrowsSchedulingConflictException() {
        LocalDateTime start1 = LocalDateTime.of(2026, 11, 10, 10, 0, 0);
        LocalDateTime end1 = LocalDateTime.of(2026, 11, 10, 11, 0, 0);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start1, end1, "Slot 1"
        );
        allocationService.allocateInterviewWithRetry(req1, tpoUser.getEmail());

        // Overlapping time for student 2 in the same room
        LocalDateTime start2 = LocalDateTime.of(2026, 11, 10, 10, 30, 0);
        LocalDateTime end2 = LocalDateTime.of(2026, 11, 10, 11, 30, 0);

        CreateAllocationRequest req2 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student2.getId(),
            testPanel.getId(), null, testRoom.getId(),
            start2, end2, "Slot 2 (Overlapping)"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req2, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("already allocated")
            .matches(ex -> "ROOM_CONFLICT".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("Same student double-booking at overlapping times in different rooms is rejected with STUDENT_CONFLICT")
    void studentOverlap_ThrowsSchedulingConflictException() {
        LocalDateTime start1 = LocalDateTime.of(2026, 11, 10, 10, 0, 0);
        LocalDateTime end1 = LocalDateTime.of(2026, 11, 10, 11, 0, 0);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start1, end1, "Slot 1"
        );
        allocationService.allocateInterviewWithRetry(req1, tpoUser.getEmail());

        // Qualify student1 for round 1 so prerequisite passes
        DriveRoundResult r1 = new DriveRoundResult();
        r1.setRound(round1);
        r1.setStudent(student1);
        r1.setStatus("QUALIFIED");
        roundResultRepository.save(r1);

        // Attempt second interview for student1 in a DIFFERENT room at overlapping time
        LocalDateTime start2 = LocalDateTime.of(2026, 11, 10, 10, 45, 0);
        LocalDateTime end2 = LocalDateTime.of(2026, 11, 10, 11, 45, 0);

        CreateAllocationRequest req2 = new CreateAllocationRequest(
            testDrive.getId(), round2.getId(), student1.getId(),
            testPanel.getId(), null, secondRoom.getId(),
            start2, end2, "Conflicting interview for student1"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req2, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("already scheduled")
            .matches(ex -> "STUDENT_CONFLICT".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("Same panel member assigned overlapping interviews in different rooms is rejected with PANEL_MEMBER_CONFLICT")
    void panelMemberOverlap_ThrowsSchedulingConflictException() {
        LocalDateTime start1 = LocalDateTime.of(2026, 11, 10, 14, 0, 0);
        LocalDateTime end1 = LocalDateTime.of(2026, 11, 10, 15, 0, 0);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start1, end1, "Slot 1"
        );
        allocationService.allocateInterviewWithRetry(req1, tpoUser.getEmail());

        // Attempt to book same interviewer testMember with student2 in secondRoom at overlapping time
        LocalDateTime start2 = LocalDateTime.of(2026, 11, 10, 14, 30, 0);
        LocalDateTime end2 = LocalDateTime.of(2026, 11, 10, 15, 30, 0);

        CreateAllocationRequest req2 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student2.getId(),
            testPanel.getId(), testMember.getId(), secondRoom.getId(),
            start2, end2, "Conflicting interviewer slot"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req2, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("Interviewer")
            .matches(ex -> "PANEL_MEMBER_CONFLICT".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("Adjacent half-open intervals [10:00, 11:00) and [11:00, 12:00) in the same room are accepted")
    void adjacentIntervals_Allowed() {
        LocalDateTime start1 = LocalDateTime.of(2026, 11, 10, 10, 0, 0);
        LocalDateTime end1 = LocalDateTime.of(2026, 11, 10, 11, 0, 0);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start1, end1, "Slot 1"
        );
        AllocationResponse res1 = allocationService.allocateInterviewWithRetry(req1, tpoUser.getEmail());
        assertThat(res1).isNotNull();

        // Exactly adjacent: starts right when slot 1 ends (11:00)
        LocalDateTime start2 = LocalDateTime.of(2026, 11, 10, 11, 0, 0);
        LocalDateTime end2 = LocalDateTime.of(2026, 11, 10, 12, 0, 0);

        CreateAllocationRequest req2 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student2.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start2, end2, "Slot 2 (Adjacent)"
        );
        AllocationResponse res2 = allocationService.allocateInterviewWithRetry(req2, tpoUser.getEmail());
        assertThat(res2).isNotNull();
        assertThat(res2.startTime()).isEqualTo(start2);
    }

    @Test
    @DisplayName("Allocation with inactive room is rejected with RESOURCE_INACTIVE")
    void inactiveRoom_ThrowsException() {
        testRoom.setActive(false);
        roomRepository.save(testRoom);

        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 10, 30),
            "Inactive room test"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("deactivated")
            .matches(ex -> "RESOURCE_INACTIVE".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("Allocation outside interviewer's registered availability is rejected with OUTSIDE_AVAILABILITY")
    void outsideInterviewerAvailability_ThrowsException() {
        // testMember is available 09:00 - 18:00; requesting 19:00 - 20:00
        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 19, 0),
            LocalDateTime.of(2026, 11, 10, 20, 0),
            "Outside availability test"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("outside interviewer")
            .matches(ex -> "OUTSIDE_AVAILABILITY".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("Allocation with end time before start time is rejected")
    void endBeforeStart_ThrowsException() {
        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 12, 0),
            LocalDateTime.of(2026, 11, 10, 11, 0), // end before start
            "Invalid time order"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("strictly before end time");
    }

    @Test
    @DisplayName("Round 2 interview rejected if student did not qualify Round 1")
    void roundPrerequisiteFailed_ThrowsException() {
        // Student1 has no Round 1 result (or result is not QUALIFIED)
        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round2.getId(), student1.getId(),
            testPanel.getId(), null, testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 14, 0),
            LocalDateTime.of(2026, 11, 10, 15, 0),
            "Round 2 test"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("did not qualify Round 1")
            .matches(ex -> "PREREQUISITE_FAILED".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("Student who qualified Round 1 can be allocated Round 2 interview")
    void roundPrerequisiteSatisfied_Succeeds() {
        DriveRoundResult r1Result = new DriveRoundResult();
        r1Result.setRound(round1);
        r1Result.setStudent(student1);
        r1Result.setStatus("QUALIFIED");
        r1Result.setScore("85");
        roundResultRepository.save(r1Result);

        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round2.getId(), student1.getId(),
            testPanel.getId(), null, testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 14, 0),
            LocalDateTime.of(2026, 11, 10, 15, 0),
            "Round 2 interview"
        );

        AllocationResponse response = allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail());
        assertThat(response).isNotNull();
        assertThat(response.roundSequence()).isEqualTo(2);
    }

    @Test
    @DisplayName("Duplicate active allocation for the same student in the same round is rejected")
    void duplicateRoundAllocation_ThrowsException() {
        CreateAllocationRequest req1 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 10, 45),
            "Slot 1"
        );
        allocationService.allocateInterviewWithRetry(req1, tpoUser.getEmail());

        CreateAllocationRequest req2 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), secondRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 15, 0),
            LocalDateTime.of(2026, 11, 10, 15, 45),
            "Duplicate round slot"
        );

        assertThatThrownBy(() -> allocationService.allocateInterviewWithRetry(req2, tpoUser.getEmail()))
            .isInstanceOf(SchedulingConflictException.class)
            .hasMessageContaining("already has an active interview allocation for Round 1")
            .matches(ex -> "DUPLICATE_STUDENT_ROUND_ALLOCATION".equals(((SchedulingConflictException) ex).getConflictType()));
    }

    @Test
    @DisplayName("checkConflict preview endpoint accurately detects room conflict without persisting")
    void checkConflict_DetectsRoomConflict() {
        // Create initial booking
        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 11, 0),
            "Live allocation"
        );
        allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail());

        // Check preview on overlapping interval
        ConflictCheckRequest checkReq = new ConflictCheckRequest(
            testDrive.getId(), round1.getId(), student2.getId(),
            testPanel.getId(), null, testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 10, 30),
            LocalDateTime.of(2026, 11, 10, 11, 30),
            null
        );

        ConflictCheckResponse preview = allocationService.checkConflict(checkReq);
        assertThat(preview.hasConflict()).isTrue();
        assertThat(preview.conflictType()).isEqualTo("ROOM_CONFLICT");
        assertThat(preview.conflictDetails()).isNotEmpty();
    }

    @Test
    @DisplayName("Cancelling an allocation updates status and frees the room for new bookings")
    void cancelAllocation_FreesRoomSlot() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 10, 11, 0);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start, end, "To be cancelled"
        );
        AllocationResponse allocated = allocationService.allocateInterviewWithRetry(req1, tpoUser.getEmail());

        // Cancel the allocation
        AllocationResponse cancelled = allocationService.cancelAllocation(allocated.id(), "Student requested reschedule", tpoUser.getEmail());
        assertThat(cancelled.status()).isEqualTo("CANCELLED");

        // Now student2 can book the exact same slot in testRoom without conflict!
        CreateAllocationRequest req2 = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student2.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            start, end, "Re-booked slot"
        );
        AllocationResponse rebooked = allocationService.allocateInterviewWithRetry(req2, tpoUser.getEmail());
        assertThat(rebooked).isNotNull();
        assertThat(rebooked.studentEmail()).isEqualTo(student2.getEmail());
    }

    @Test
    @DisplayName("Updating an allocation without self-overlap succeeds")
    void updateAllocation_WithoutSelfOverlap_Succeeds() {
        CreateAllocationRequest req = new CreateAllocationRequest(
            testDrive.getId(), round1.getId(), student1.getId(),
            testPanel.getId(), testMember.getId(), testRoom.getId(),
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 11, 0),
            "Original notes"
        );
        AllocationResponse alloc = allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail());

        // Update time by 15 mins (shift to 10:15 - 11:15)
        UpdateAllocationRequest updateReq = new UpdateAllocationRequest(
            null, null, null,
            LocalDateTime.of(2026, 11, 10, 10, 15),
            LocalDateTime.of(2026, 11, 10, 11, 15),
            null,
            "Updated notes"
        );

        AllocationResponse updated = allocationService.updateAllocation(alloc.id(), updateReq, tpoUser.getEmail());
        assertThat(updated.startTime()).isEqualTo(LocalDateTime.of(2026, 11, 10, 10, 15));
        assertThat(updated.notes()).isEqualTo("Updated notes");
    }
}
