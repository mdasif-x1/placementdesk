package com.placementdesk.placementdesk_backend.scheduling.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationHistoryResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.RescheduleAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.StudentScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException;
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
class ScheduleReschedulingAndHistoryTest {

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
    private DriveRound testRound;
    private DriveApplication app1;
    private DriveApplication app2;
    private InterviewRoom room1;
    private InterviewRoom room2;
    private InterviewPanel panel;
    private InterviewPanelMember member1;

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
        tpoUser.setEmail("tpo.resched." + now + "@test.edu");
        tpoUser.setPasswordHash("hash");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");
        tpoUser = userRepository.save(tpoUser);

        student1 = new User();
        student1.setEmail("s1.resched." + now + "@test.edu");
        student1.setPasswordHash("hash");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("s2.resched." + now + "@test.edu");
        student2.setPasswordHash("hash");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        createProfile(student1, "Candidate One", "CS-201");
        createProfile(student2, "Candidate Two", "CS-202");

        Company company = new Company();
        company.setName("Nexus Corp " + now);
        company = companyRepository.save(company);

        testDrive = new DriveDraft();
        testDrive.setCompany(company);
        testDrive.setTitle("Drive " + now);
        testDrive.setStatus("IN_PROGRESS");
        testDrive.setEligibleBranches("[\"CSE\"]");
        testDrive = driveDraftRepository.save(testDrive);

        testRound = new DriveRound();
        testRound.setDrive(testDrive);
        testRound.setRoundSequence(1);
        testRound.setName("Technical Round");
        testRound.setRoundType("TECHNICAL_INTERVIEW");
        testRound.setResultsPublished(false);
        testRound = driveRoundRepository.save(testRound);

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

        room1 = new InterviewRoom();
        room1.setName("Room A-" + now);
        room1.setBuilding("Academic Block");
        room1.setCapacity(2);
        room1.setActive(true);
        room1 = roomRepository.save(room1);

        room2 = new InterviewRoom();
        room2.setName("Room B-" + now);
        room2.setBuilding("Academic Block");
        room2.setCapacity(2);
        room2.setActive(true);
        room2 = roomRepository.save(room2);

        panel = new InterviewPanel();
        panel.setDrive(testDrive);
        panel.setRound(testRound);
        panel.setName("Panel Core " + now);
        panel.setActive(true);
        panel = panelRepository.save(panel);

        member1 = new InterviewPanelMember();
        member1.setPanel(panel);
        member1.setName("Prof. Alan Turing");
        member1.setEmail("aturing." + now + "@univ.edu");
        member1.setActive(true);
        member1 = panelMemberRepository.save(member1);

        LocalDateTime baseDate = LocalDateTime.now().plusDays(3).withHour(9).withMinute(0).withSecond(0).withNano(0);
        InterviewAvailabilitySlot slot = new InterviewAvailabilitySlot();
        slot.setPanelMember(member1);
        slot.setStartTime(baseDate);
        slot.setEndTime(baseDate.plusHours(8));
        slot.setActive(true);
        availabilitySlotRepository.save(slot);
    }

    private void createProfile(User user, String fullName, String rollNo) {
        StudentProfile p = new StudentProfile();
        p.setUser(user);
        p.setFullName(fullName);
        p.setRollNumber(rollNo);
        p.setBranch("CSE");
        p.setBatch("2021-2025");
        p.setProfileState(ProfileState.SUBMITTED);
        studentProfileRepository.save(p);
    }

    @Test
    @DisplayName("T40: Reschedule requires mandatory reason and fails if reason is blank")
    void testRescheduleRequiresMandatoryReason() {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        var alloc = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student1.getId(),
            panel.getId(),
            member1.getId(),
            room1.getId(),
            start,
            end,
            null
        ), tpoUser.getEmail());

        assertThatThrownBy(() -> allocationService.rescheduleAllocation(
            alloc.id(),
            new RescheduleAllocationRequest(
                start.plusHours(1),
                end.plusHours(1),
                room1.getId(),
                member1.getId(),
                "   ", // blank reason
                null
            ),
            tpoUser.getEmail()
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("reason is mandatory");
    }

    @Test
    @DisplayName("T40: Reschedule performs fresh conflict verification and aborts if room is double-booked")
    void testRescheduleConflictVerification() {
        LocalDateTime start1 = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end1 = start1.plusMinutes(45);

        LocalDateTime start2 = LocalDateTime.now().plusDays(3).withHour(11).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end2 = start2.plusMinutes(45);

        var alloc1 = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student1.getId(),
            panel.getId(),
            member1.getId(),
            room1.getId(),
            start1,
            end1,
            null
        ), tpoUser.getEmail());

        // Allocate student 2 in room 1 at 11:00
        allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student2.getId(),
            panel.getId(),
            null,
            room1.getId(),
            start2,
            end2,
            null
        ), tpoUser.getEmail());

        // Attempt to reschedule alloc1 into start2/end2 in room1 -> collision
        assertThatThrownBy(() -> allocationService.rescheduleAllocation(
            alloc1.id(),
            new RescheduleAllocationRequest(
                start2,
                end2,
                room1.getId(),
                null,
                "Candidate requested slot change",
                null
            ),
            tpoUser.getEmail()
        )).isInstanceOf(SchedulingConflictException.class)
          .hasMessageContaining("already allocated");
    }

    @Test
    @DisplayName("T40: Reschedule increments version, invalidates previous acknowledgement, and records audit history")
    void testRescheduleIncrementsVersionAndResetsAcknowledgement() {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        var alloc = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student1.getId(),
            panel.getId(),
            member1.getId(),
            room1.getId(),
            start,
            end,
            null
        ), tpoUser.getEmail());

        // Publish schedule version 1
        allocationService.publishSchedule(testRound.getId(), new PublishScheduleRequest("v1 Published"), tpoUser.getEmail());

        // Student acknowledges version 1
        allocationService.acknowledgeSchedule(alloc.id(), student1.getId(), "127.0.0.1", "Agent");

        List<StudentScheduleResponse> schedulesV1 = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(schedulesV1.get(0).isAcknowledged()).isTrue();
        assertThat(schedulesV1.get(0).scheduleVersion()).isEqualTo(1);
        assertThat(schedulesV1.get(0).isChanged()).isFalse();

        // TPO reschedules interview to new slot in room 2
        LocalDateTime newStart = LocalDateTime.now().plusDays(3).withHour(14).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime newEnd = newStart.plusMinutes(45);

        AllocationResponse reschedResp = allocationService.rescheduleAllocation(
            alloc.id(),
            new RescheduleAllocationRequest(
                newStart,
                newEnd,
                room2.getId(),
                null,
                "Interviewer unavailable in morning slot",
                "Updated venue instructions"
            ),
            tpoUser.getEmail()
        );

        assertThat(reschedResp.scheduleVersion()).isEqualTo(2);
        assertThat(reschedResp.rescheduledAt()).isNotNull();

        // Student published view now reflects changed slot and reset acknowledgement
        List<StudentScheduleResponse> schedulesV2 = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(schedulesV2).hasSize(1);
        assertThat(schedulesV2.get(0).scheduleVersion()).isEqualTo(2);
        assertThat(schedulesV2.get(0).isAcknowledged()).isFalse(); // Previous acknowledgement invalidated!
        assertThat(schedulesV2.get(0).isChanged()).isTrue();
        assertThat(schedulesV2.get(0).previousSlotSummary()).contains(room1.getName());

        // Verify history timeline
        List<AllocationHistoryResponse> history = allocationService.getAllocationHistory(alloc.id());
        assertThat(history).isNotEmpty();
        assertThat(history.stream().anyMatch(h -> "RESCHEDULED".equals(h.actionType()))).isTrue();
        AllocationHistoryResponse reschedHistory = history.stream().filter(h -> "RESCHEDULED".equals(h.actionType())).findFirst().get();
        assertThat(reschedHistory.reason()).isEqualTo("Interviewer unavailable in morning slot");
        assertThat(reschedHistory.previousRoomName()).isEqualTo(room1.getName());
        assertThat(reschedHistory.newRoomName()).isEqualTo(room2.getName());
        assertThat(reschedHistory.scheduleVersion()).isEqualTo(2);
    }

    @Test
    @DisplayName("T40: Cancellation requires mandatory reason and immediately frees room for new allocation")
    void testCancellationRequiresReasonAndFreesSlot() {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(15).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        var alloc = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student1.getId(),
            panel.getId(),
            member1.getId(),
            room1.getId(),
            start,
            end,
            null
        ), tpoUser.getEmail());

        // Blank cancellation reason throws IllegalArgumentException
        assertThatThrownBy(() -> allocationService.cancelAllocationWithReason(
            alloc.id(),
            "   ",
            tpoUser.getEmail()
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("Cancellation reason is mandatory");

        // Valid cancellation
        AllocationResponse cancelResp = allocationService.cancelAllocationWithReason(
            alloc.id(),
            "Candidate withdrew from drive",
            tpoUser.getEmail()
        );
        assertThat(cancelResp.status()).isEqualTo("CANCELLED");
        assertThat(cancelResp.cancellationReason()).isEqualTo("Candidate withdrew from drive");

        // The room and slot are now free: Student 2 can be allocated at the exact same time without collision
        var alloc2 = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student2.getId(),
            panel.getId(),
            null,
            room1.getId(),
            start,
            end,
            null
        ), tpoUser.getEmail());

        assertThat(alloc2.status()).isEqualTo("SCHEDULED");
    }
}
