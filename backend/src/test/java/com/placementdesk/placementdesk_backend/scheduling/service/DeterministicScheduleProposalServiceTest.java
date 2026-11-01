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
import com.placementdesk.placementdesk_backend.scheduling.dto.GenerateProposalRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleProposalResponse;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DeterministicScheduleProposalServiceTest {

    @Autowired
    private DeterministicScheduleProposalService proposalService;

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
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private DriveRoundResultRepository roundResultRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private StudentProfileRepository studentProfileRepository;

    private User tpoUser;
    private User student1;
    private User student2;
    private User student3;
    private DriveDraft testDrive;
    private DriveRound round1;
    private InterviewRoom room1;
    private InterviewRoom room2;
    private InterviewPanel panel1;
    private InterviewPanelMember member1;
    private InterviewAvailabilitySlot slot1;

    @BeforeEach
    void setup() {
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

        long suffix = System.nanoTime();
        tpoUser = new User();
        tpoUser.setEmail("tpo.prop." + suffix + "@test.edu");
        tpoUser.setPasswordHash("hashed_pwd");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");
        tpoUser = userRepository.save(tpoUser);

        student1 = new User();
        student1.setEmail("student1.prop." + suffix + "@test.edu");
        student1.setPasswordHash("hashed_pwd");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("student2.prop." + suffix + "@test.edu");
        student2.setPasswordHash("hashed_pwd");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        student3 = new User();
        student3.setEmail("student3.prop." + suffix + "@test.edu");
        student3.setPasswordHash("hashed_pwd");
        student3.setRole(studentRole);
        student3.setAccountState("APPROVED");
        student3 = userRepository.save(student3);

        createProfile(student1, "Aarav Sharma", "CS-001");
        createProfile(student2, "Bhavna Patel", "CS-002");
        createProfile(student3, "Chirag Reddy", "CS-003");

        Company company = new Company();
        company.setName("Tech Corp " + suffix);
        company = companyRepository.save(company);

        testDrive = new DriveDraft();
        testDrive.setCompany(company);
        testDrive.setTitle("Software Engineer Proposal Drive " + suffix);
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

        createApplication(testDrive, student1);
        createApplication(testDrive, student2);
        createApplication(testDrive, student3);

        room1 = new InterviewRoom();
        room1.setName("Room 101-" + suffix);
        room1.setBuilding("Block A");
        room1.setCapacity(2);
        room1.setActive(true);
        room1 = roomRepository.save(room1);

        room2 = new InterviewRoom();
        room2.setName("Room 102-" + suffix);
        room2.setBuilding("Block A");
        room2.setCapacity(2);
        room2.setActive(true);
        room2 = roomRepository.save(room2);

        panel1 = new InterviewPanel();
        panel1.setDrive(testDrive);
        panel1.setRound(round1);
        panel1.setName("Engineering Panel " + suffix);
        panel1.setActive(true);
        panel1 = panelRepository.save(panel1);

        member1 = new InterviewPanelMember();
        member1.setPanel(panel1);
        member1.setName("Lead Interviewer " + suffix);
        member1.setEmail("interviewer." + suffix + "@tech.corp");
        member1.setActive(true);
        member1 = panelMemberRepository.save(member1);

        LocalDateTime morningStart = LocalDateTime.of(2026, 11, 20, 9, 0);
        LocalDateTime morningEnd = LocalDateTime.of(2026, 11, 20, 12, 0);
        slot1 = new InterviewAvailabilitySlot();
        slot1.setPanelMember(member1);
        slot1.setStartTime(morningStart);
        slot1.setEndTime(morningEnd);
        slot1.setActive(true);
        slot1 = availabilitySlotRepository.save(slot1);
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

    private void createApplication(DriveDraft drive, User student) {
        DriveApplication app = new DriveApplication();
        app.setDrive(drive);
        app.setStudent(student);
        app.setCriteriaVersion(1);
        app.setAcademicVersion(1L);
        app.setStatus("APPLIED");
        applicationRepository.save(app);
    }

    @Test
    @DisplayName("T38 Verification Checklist: Same input produces the exact same deterministic schedule proposal")
    void sameInput_ProducesExactSameProposal() {
        GenerateProposalRequest request = new GenerateProposalRequest(
            testDrive.getId(),
            round1.getId(),
            45,
            15,
            LocalDateTime.of(2026, 11, 20, 9, 0),
            LocalDateTime.of(2026, 11, 20, 12, 0),
            List.of(panel1.getId()),
            List.of(room1.getId(), room2.getId())
        );

        ScheduleProposalResponse proposal1 = proposalService.generateProposal(request, tpoUser.getEmail());

        assertThat(proposal1.proposedCount()).isEqualTo(3);
        assertThat(proposal1.unallocatedCount()).isEqualTo(0);

        // Verify sorted ordering: student1 (CS-001) first, student2 (CS-002) second, student3 (CS-003) third
        assertThat(proposal1.proposedAllocations().get(0).studentRollNumber()).isEqualTo("CS-001");
        assertThat(proposal1.proposedAllocations().get(0).startTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 0));
        assertThat(proposal1.proposedAllocations().get(0).endTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 9, 45));

        assertThat(proposal1.proposedAllocations().get(1).studentRollNumber()).isEqualTo("CS-002");
        assertThat(proposal1.proposedAllocations().get(1).startTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 10, 0));
        assertThat(proposal1.proposedAllocations().get(1).endTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 10, 45));

        assertThat(proposal1.proposedAllocations().get(2).studentRollNumber()).isEqualTo("CS-003");
        assertThat(proposal1.proposedAllocations().get(2).startTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 11, 0));
        assertThat(proposal1.proposedAllocations().get(2).endTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 11, 45));

        // Delete proposals to reset and run again
        allocationRepository.deleteByRound_IdAndProposalStatus(round1.getId(), "PROPOSED");

        ScheduleProposalResponse proposal2 = proposalService.generateProposal(request, tpoUser.getEmail());

        assertThat(proposal2.proposedCount()).isEqualTo(proposal1.proposedCount());
        for (int i = 0; i < proposal1.proposedAllocations().size(); i++) {
            assertThat(proposal2.proposedAllocations().get(i).studentRollNumber())
                .isEqualTo(proposal1.proposedAllocations().get(i).studentRollNumber());
            assertThat(proposal2.proposedAllocations().get(i).startTime())
                .isEqualTo(proposal1.proposedAllocations().get(i).startTime());
            assertThat(proposal2.proposedAllocations().get(i).endTime())
                .isEqualTo(proposal1.proposedAllocations().get(i).endTime());
            assertThat(proposal2.proposedAllocations().get(i).roomId())
                .isEqualTo(proposal1.proposedAllocations().get(i).roomId());
        }
    }

    @Test
    @DisplayName("T38 Verification Checklist: Insufficient slots produces clear unallocated list with diagnostic reasons")
    void insufficientSlots_ProducesClearUnallocatedList() {
        // Constrain window to 9:00 - 10:30 (fits only 1 slot of 45m + 15m break, or at most 1 interview)
        GenerateProposalRequest request = new GenerateProposalRequest(
            testDrive.getId(),
            round1.getId(),
            45,
            15,
            LocalDateTime.of(2026, 11, 20, 9, 0),
            LocalDateTime.of(2026, 11, 20, 10, 0),
            List.of(panel1.getId()),
            List.of(room1.getId())
        );

        ScheduleProposalResponse proposal = proposalService.generateProposal(request, tpoUser.getEmail());

        assertThat(proposal.totalCandidatesCount()).isEqualTo(3);
        assertThat(proposal.proposedCount()).isEqualTo(1);
        assertThat(proposal.unallocatedCount()).isEqualTo(2);

        // 1 student scheduled
        assertThat(proposal.proposedAllocations().get(0).studentRollNumber()).isEqualTo("CS-001");

        // Remaining 2 students clearly listed with diagnostic reasons
        assertThat(proposal.unallocatedStudents()).hasSize(2);
        assertThat(proposal.unallocatedStudents().get(0).rollNumber()).isEqualTo("CS-002");
        assertThat(proposal.unallocatedStudents().get(0).reason()).isEqualTo("CAPACITY_EXHAUSTED");
        assertThat(proposal.unallocatedStudents().get(1).rollNumber()).isEqualTo("CS-003");
        assertThat(proposal.unallocatedStudents().get(1).reason()).isEqualTo("CAPACITY_EXHAUSTED");
    }

    @Test
    @DisplayName("T38 Verification Checklist: Algorithm respects manually edited allocations and avoids collision")
    void algorithmRespectsExistingAllocations() {
        DriveApplication app1 = applicationRepository.findByDrive_IdAndStudent_Id(testDrive.getId(), student1.getId()).orElseThrow();

        // Manually book student 1 into room 1 from 9:00 to 10:00
        allocationRepository.save(new InterviewAllocation(
            testDrive,
            round1,
            app1,
            student1,
            panel1,
            member1,
            room1,
            LocalDateTime.of(2026, 11, 20, 9, 0),
            LocalDateTime.of(2026, 11, 20, 10, 0),
            "Manual confirmed interview",
            tpoUser
        ));

        GenerateProposalRequest request = new GenerateProposalRequest(
            testDrive.getId(),
            round1.getId(),
            45,
            15,
            LocalDateTime.of(2026, 11, 20, 9, 0),
            LocalDateTime.of(2026, 11, 20, 12, 0),
            List.of(panel1.getId()),
            List.of(room1.getId())
        );

        ScheduleProposalResponse proposal = proposalService.generateProposal(request, tpoUser.getEmail());

        // student1 is already scheduled, so proposal only schedules student2 and student3
        assertThat(proposal.proposedCount()).isEqualTo(2);
        assertThat(proposal.unallocatedCount()).isEqualTo(0);

        // First proposed slot must start AFTER the existing manual booking (10:00)
        assertThat(proposal.proposedAllocations().get(0).studentRollNumber()).isEqualTo("CS-002");
        assertThat(proposal.proposedAllocations().get(0).startTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 10, 0));

        assertThat(proposal.proposedAllocations().get(1).studentRollNumber()).isEqualTo("CS-003");
        assertThat(proposal.proposedAllocations().get(1).startTime())
            .isEqualTo(LocalDateTime.of(2026, 11, 20, 11, 0));
    }
}
