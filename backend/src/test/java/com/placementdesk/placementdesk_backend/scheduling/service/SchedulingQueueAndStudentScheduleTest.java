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
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleProposalResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleQueueParticipantResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.StudentScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAvailabilitySlotRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelMemberRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewRoomRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchedulingQueueAndStudentScheduleTest {

    @Autowired
    private SchedulingAllocationService allocationService;

    @Autowired
    private InterviewAllocationRepository allocationRepository;

    @Autowired
    private InterviewRoomRepository roomRepository;

    @Autowired
    private InterviewPanelRepository panelRepository;

    @Autowired
    private InterviewPanelMemberRepository panelMemberRepository;

    @Autowired
    private InterviewAvailabilitySlotRepository availabilitySlotRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DriveDraftRepository driveDraftRepository;

    @Autowired
    private DriveRoundRepository driveRoundRepository;

    @Autowired
    private DriveRoundResultRepository roundResultRepository;

    @Autowired
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private StudentProfileRepository studentProfileRepository;

    private User tpoUser;
    private User student1;
    private User student2;
    private DriveDraft testDrive;
    private DriveRound round1;
    private DriveRound round2;
    private DriveApplication app1;
    private DriveApplication app2;
    private InterviewRoom room;
    private InterviewPanel panel;
    private InterviewPanelMember member;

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

        long now = System.nanoTime();
        tpoUser = new User();
        tpoUser.setEmail("tpo.q." + now + "@test.edu");
        tpoUser.setPasswordHash("hash");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");
        tpoUser = userRepository.save(tpoUser);

        student1 = new User();
        student1.setEmail("s1.q." + now + "@test.edu");
        student1.setPasswordHash("hash");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("s2.q." + now + "@test.edu");
        student2.setPasswordHash("hash");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        createProfile(student1, "Aarav Sharma", "CS-101");
        createProfile(student2, "Bhavna Patel", "CS-102");

        Company company = new Company();
        company.setName("Acme Tech " + now);
        company = companyRepository.save(company);

        testDrive = new DriveDraft();
        testDrive.setCompany(company);
        testDrive.setTitle("Drive " + now);
        testDrive.setStatus("IN_PROGRESS");
        testDrive.setEligibleBranches("[\"CSE\"]");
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

        room = new InterviewRoom();
        room.setName("Room 201-" + now);
        room.setBuilding("Admin Block");
        room.setCapacity(2);
        room.setActive(true);
        room = roomRepository.save(room);

        panel = new InterviewPanel();
        panel.setDrive(testDrive);
        panel.setRound(round1);
        panel.setName("Interview Panel " + now);
        panel.setActive(true);
        panel = panelRepository.save(panel);

        member = new InterviewPanelMember();
        member.setPanel(panel);
        member.setName("Interviewer " + now);
        member.setEmail("int." + now + "@tech.org");
        member.setActive(true);
        member = panelMemberRepository.save(member);
    }

    private void createProfile(User user, String name, String roll) {
        StudentProfile p = new StudentProfile();
        p.setUser(user);
        p.setFullName(name);
        p.setRollNumber(roll);
        p.setBranch("CSE");
        p.setBatch("2026");
        p.setProfileState(ProfileState.SUBMITTED);
        studentProfileRepository.save(p);
    }

    @Test
    @DisplayName("T37: Candidate queue shows qualified candidates with correct allocation status")
    void getScheduleQueue_ReturnsCorrectCandidatesAndStatus() {
        // Initially, both student1 and student2 are qualified for round 1 and UNSCHEDULED
        List<ScheduleQueueParticipantResponse> queue = allocationService.getScheduleQueueForRound(round1.getId());
        assertThat(queue).hasSize(2);
        assertThat(queue.get(0).rollNumber()).isEqualTo("CS-101");
        assertThat(queue.get(0).allocationStatus()).isEqualTo("UNSCHEDULED");
        assertThat(queue.get(0).isAllocated()).isFalse();

        // Create an allocation for student 1
        InterviewAllocation alloc = new InterviewAllocation(
            testDrive,
            round1,
            app1,
            student1,
            panel,
            member,
            room,
            LocalDateTime.of(2026, 11, 20, 10, 0),
            LocalDateTime.of(2026, 11, 20, 10, 45),
            "Technical interview",
            tpoUser
        );
        allocationRepository.save(alloc);

        // Re-check queue
        List<ScheduleQueueParticipantResponse> updatedQueue = allocationService.getScheduleQueueForRound(round1.getId());
        assertThat(updatedQueue).hasSize(2);

        ScheduleQueueParticipantResponse s1Queue = updatedQueue.stream()
            .filter(q -> q.studentId().equals(student1.getId()))
            .findFirst().orElseThrow();
        assertThat(s1Queue.isAllocated()).isTrue();
        assertThat(s1Queue.allocationStatus()).isEqualTo("SCHEDULED");
        assertThat(s1Queue.startTime()).isEqualTo(LocalDateTime.of(2026, 11, 20, 10, 0));

        ScheduleQueueParticipantResponse s2Queue = updatedQueue.stream()
            .filter(q -> q.studentId().equals(student2.getId()))
            .findFirst().orElseThrow();
        assertThat(s2Queue.isAllocated()).isFalse();
        assertThat(s2Queue.allocationStatus()).isEqualTo("UNSCHEDULED");
    }

    @Test
    @DisplayName("T37: Round 2 queue requires qualification from Round 1")
    void getScheduleQueue_Round2RequiresRound1Qualification() {
        // Round 2 should be empty initially since neither student passed round 1
        List<ScheduleQueueParticipantResponse> queueRound2 = allocationService.getScheduleQueueForRound(round2.getId());
        assertThat(queueRound2).isEmpty();

        // Qualify student 1 in Round 1
        DriveRoundResult r1 = new DriveRoundResult(round1, student1, "QUALIFIED", "85", "Passed tech round", tpoUser);
        roundResultRepository.save(r1);

        // Now student 1 appears in Round 2 queue
        queueRound2 = allocationService.getScheduleQueueForRound(round2.getId());
        assertThat(queueRound2).hasSize(1);
        assertThat(queueRound2.get(0).studentId()).isEqualTo(student1.getId());
        assertThat(queueRound2.get(0).rollNumber()).isEqualTo("CS-101");
    }

    @Test
    @DisplayName("T37 Privacy: Draft interview schedules are strictly hidden from student")
    void studentSchedules_HidesDraftAllocations() {
        // Create draft allocation (isPublished = false)
        InterviewAllocation draftAlloc = new InterviewAllocation(
            testDrive,
            round1,
            app1,
            student1,
            panel,
            member,
            room,
            LocalDateTime.of(2026, 11, 20, 10, 0),
            LocalDateTime.of(2026, 11, 20, 10, 45),
            "Technical interview draft",
            tpoUser
        );
        draftAlloc.setPublished(false);
        draftAlloc.setScheduleVersion(1);
        allocationRepository.save(draftAlloc);

        // Student queries their schedules
        List<StudentScheduleResponse> studentSchedules = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(studentSchedules).isEmpty();

        // Publish allocation (simulating Day 20 publication)
        draftAlloc.setPublished(true);
        allocationRepository.save(draftAlloc);

        // Now visible
        studentSchedules = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(studentSchedules).hasSize(1);
        assertThat(studentSchedules.get(0).roomName()).isEqualTo(room.getName());
        assertThat(studentSchedules.get(0).roundName()).isEqualTo(round1.getName());
    }

    @Test
    @DisplayName("T38 Proposal Actions: Accept and Reject transition proposal status and allocation status")
    void proposalActions_AcceptAndReject() {
        // Create a proposed allocation
        InterviewAllocation proposedAlloc = new InterviewAllocation(
            testDrive,
            round1,
            app1,
            student1,
            panel,
            member,
            room,
            LocalDateTime.of(2026, 11, 20, 10, 0),
            LocalDateTime.of(2026, 11, 20, 10, 45),
            "System generated proposal",
            tpoUser
        );
        proposedAlloc.setGeneratedBy("SYSTEM_PROPOSAL");
        proposedAlloc.setProposalStatus("PROPOSED");
        proposedAlloc.setStatus("SCHEDULED");
        proposedAlloc.setPublished(false);
        proposedAlloc = allocationRepository.save(proposedAlloc);

        // Accept proposal
        AllocationResponse accepted = allocationService.acceptProposal(proposedAlloc.getId(), tpoUser.getEmail());
        assertThat(accepted.proposalStatus()).isEqualTo("ACCEPTED");
        assertThat(accepted.status()).isEqualTo("SCHEDULED");

        // Create another proposed allocation and reject it
        InterviewAllocation proposed2 = new InterviewAllocation(
            testDrive,
            round1,
            app2,
            student2,
            panel,
            member,
            room,
            LocalDateTime.of(2026, 11, 20, 11, 0),
            LocalDateTime.of(2026, 11, 20, 11, 45),
            "System generated proposal 2",
            tpoUser
        );
        proposed2.setGeneratedBy("SYSTEM_PROPOSAL");
        proposed2.setProposalStatus("PROPOSED");
        proposed2.setStatus("SCHEDULED");
        proposed2.setPublished(false);
        proposed2 = allocationRepository.save(proposed2);

        AllocationResponse rejected = allocationService.rejectProposal(proposed2.getId(), "Slot unsuitable", tpoUser.getEmail());
        assertThat(rejected.proposalStatus()).isEqualTo("REJECTED");
        assertThat(rejected.status()).isEqualTo("CANCELLED");
    }
}
