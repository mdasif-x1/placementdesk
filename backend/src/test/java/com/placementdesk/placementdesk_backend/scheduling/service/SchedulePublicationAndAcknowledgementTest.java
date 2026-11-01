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
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PublishScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ScheduleAcknowledgementResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.StudentScheduleResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.entity.PublishedScheduleVersion;
import com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAvailabilitySlotRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelMemberRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewPanelRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewRoomRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.PublishedScheduleVersionRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.ScheduleAcknowledgementRepository;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchedulePublicationAndAcknowledgementTest {

    @Autowired
    private SchedulingAllocationService allocationService;

    @Autowired
    private InterviewAllocationRepository allocationRepository;

    @Autowired
    private PublishedScheduleVersionRepository publishedVersionRepository;

    @Autowired
    private ScheduleAcknowledgementRepository acknowledgementRepository;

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
        tpoUser.setEmail("tpo.pub." + now + "@test.edu");
        tpoUser.setPasswordHash("hash");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");
        tpoUser = userRepository.save(tpoUser);

        student1 = new User();
        student1.setEmail("s1.pub." + now + "@test.edu");
        student1.setPasswordHash("hash");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("s2.pub." + now + "@test.edu");
        student2.setPasswordHash("hash");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        createProfile(student1, "Candidate Alpha", "CS-101");
        createProfile(student2, "Candidate Beta", "CS-102");

        Company company = new Company();
        company.setName("Apex Systems " + now);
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
        testRound.setName("Technical Interview");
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
        room1.setName("Room 101-" + now);
        room1.setBuilding("Engineering Block");
        room1.setCapacity(2);
        room1.setActive(true);
        room1 = roomRepository.save(room1);

        panel = new InterviewPanel();
        panel.setDrive(testDrive);
        panel.setRound(testRound);
        panel.setName("Technical Panel " + now);
        panel.setActive(true);
        panel = panelRepository.save(panel);

        member1 = new InterviewPanelMember();
        member1.setPanel(panel);
        member1.setName("Dr. Robert Lee");
        member1.setEmail("rlee." + now + "@univ.edu");
        member1.setActive(true);
        member1 = panelMemberRepository.save(member1);

        LocalDateTime baseDate = LocalDateTime.now().plusDays(2).withHour(9).withMinute(0).withSecond(0).withNano(0);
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
    @DisplayName("T39: Successful schedule publication sets isPublished=true, increments version and logs version record")
    void testSuccessfulSchedulePublication() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student1.getId(),
            panel.getId(),
            member1.getId(),
            room1.getId(),
            start,
            end,
            "Initial allocation instructions"
        ), tpoUser.getEmail());

        // Prior to publication, draft schedule is invisible to student
        List<StudentScheduleResponse> prePub = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(prePub).isEmpty();

        // TPO publishes schedule
        PublishScheduleResponse pubRes = allocationService.publishSchedule(
            testRound.getId(),
            new PublishScheduleRequest("Round 1 Schedule Published"),
            tpoUser.getEmail()
        );

        assertThat(pubRes).isNotNull();
        assertThat(pubRes.scheduleVersion()).isEqualTo(1);
        assertThat(pubRes.publishedAllocationsCount()).isEqualTo(1);

        // Verify PublishedScheduleVersion record
        List<PublishedScheduleVersion> versions = publishedVersionRepository.findByRound_IdOrderByScheduleVersionDesc(testRound.getId());
        assertThat(versions).hasSize(1);
        assertThat(versions.get(0).getScheduleVersion()).isEqualTo(1);
        assertThat(versions.get(0).getTotalAllocations()).isEqualTo(1);

        // Student now sees published schedule
        List<StudentScheduleResponse> postPub = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(postPub).hasSize(1);
        assertThat(postPub.get(0).scheduleVersion()).isEqualTo(1);
        assertThat(postPub.get(0).isAcknowledged()).isFalse();
    }

    @Test
    @DisplayName("T39: Student acknowledges published schedule and duplicate acknowledgement is idempotent")
    void testStudentAcknowledgementAndIdempotency() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(11).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        var allocResp = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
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

        // Publish schedule
        allocationService.publishSchedule(testRound.getId(), new PublishScheduleRequest("Published v1"), tpoUser.getEmail());

        // Student acknowledges slot
        ScheduleAcknowledgementResponse ack1 = allocationService.acknowledgeSchedule(
            allocResp.id(),
            student1.getId(),
            "127.0.0.1",
            "Mozilla/5.0"
        );
        assertThat(ack1.isAcknowledged()).isTrue();
        assertThat(ack1.scheduleVersion()).isEqualTo(1);

        // Idempotent second acknowledgement returns existing acknowledgment timestamp without error
        ScheduleAcknowledgementResponse ack2 = allocationService.acknowledgeSchedule(
            allocResp.id(),
            student1.getId(),
            "127.0.0.1",
            "Mozilla/5.0"
        );
        assertThat(ack2.isAcknowledged()).isTrue();
        assertThat(ack2.acknowledgedAt()).isEqualTo(ack1.acknowledgedAt());

        // Student schedule response now shows acknowledged
        List<StudentScheduleResponse> schedules = allocationService.getPublishedSchedulesForStudent(student1.getEmail());
        assertThat(schedules).hasSize(1);
        assertThat(schedules.get(0).isAcknowledged()).isTrue();
        assertThat(schedules.get(0).acknowledgedAt()).isNotNull();
    }

    @Test
    @DisplayName("T39: Unauthorized student cannot acknowledge another candidate's interview slot")
    void testUnauthorizedStudentCannotAcknowledgeAnotherSlot() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(14).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        var allocResp = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
            testDrive.getId(),
            testRound.getId(),
            student1.getId(), // belongs to student1
            panel.getId(),
            member1.getId(),
            room1.getId(),
            start,
            end,
            null
        ), tpoUser.getEmail());

        allocationService.publishSchedule(testRound.getId(), new PublishScheduleRequest("Published"), tpoUser.getEmail());

        // Student2 attempts to acknowledge student1's allocation -> AccessDeniedException
        assertThatThrownBy(() -> allocationService.acknowledgeSchedule(
            allocResp.id(),
            student2.getId(),
            "127.0.0.1",
            "Agent"
        )).isInstanceOf(AccessDeniedException.class)
          .hasMessageContaining("not authorized");
    }

    @Test
    @DisplayName("T39: Student cannot acknowledge an unpublished draft schedule slot")
    void testCannotAcknowledgeUnpublishedDraft() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(15).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime end = start.plusMinutes(45);

        var allocResp = allocationService.allocateInterviewWithRetry(new CreateAllocationRequest(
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

        // Allocation is created in draft mode (isPublished = false)
        assertThatThrownBy(() -> allocationService.acknowledgeSchedule(
            allocResp.id(),
            student1.getId(),
            "127.0.0.1",
            "Agent"
        )).isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("unpublished schedule draft");
    }
}
