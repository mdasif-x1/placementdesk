package com.placementdesk.placementdesk_backend.scheduling;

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
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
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
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
public class SchedulingAllocationConcurrencyTest {

    @Autowired
    private SchedulingAllocationService allocationService;

    @Autowired
    private InterviewAllocationRepository allocationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private StudentProfileRepository profileRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DriveDraftRepository driveRepository;

    @Autowired
    private DriveRoundRepository roundRepository;

    @Autowired
    private DriveRoundResultRepository roundResultRepository;

    @Autowired
    private com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository roundAuditLogRepository;

    @Autowired
    private DriveApplicationRepository applicationRepository;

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
    private DriveDraft drive;
    private DriveRound round1;
    private DriveRound round2;
    private InterviewRoom roomA;
    private InterviewRoom roomB;
    private InterviewPanel panel;
    private InterviewPanelMember memberA;
    private InterviewPanelMember memberB;

    @BeforeEach
    void setUp() {
        allocationRepository.deleteAll();
        availabilitySlotRepository.deleteAll();
        panelMemberRepository.deleteAll();
        panelRepository.deleteAll();
        roomRepository.deleteAll();
        roundResultRepository.deleteAll();
        roundAuditLogRepository.deleteAll();
        roundRepository.deleteAll();
        applicationRepository.deleteAll();
        driveRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();
        roleRepository.deleteAll();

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
        tpoUser.setEmail("tpo.conc." + now + "@test.edu");
        tpoUser.setPasswordHash("hashed_pwd");
        tpoUser.setRole(tpoRole);
        tpoUser.setAccountState("APPROVED");
        tpoUser = userRepository.save(tpoUser);

        student1 = new User();
        student1.setEmail("s1.conc." + now + "@test.edu");
        student1.setPasswordHash("hashed_pwd");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("s2.conc." + now + "@test.edu");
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

        drive = new DriveDraft();
        drive.setCompany(company);
        drive.setTitle("Campus Placement Drive " + now);
        drive.setStatus("IN_PROGRESS");
        drive.setEligibleBranches("[\"CSE\",\"ECE\"]");
        drive = driveRepository.save(drive);

        round1 = new DriveRound();
        round1.setDrive(drive);
        round1.setRoundSequence(1);
        round1.setName("Round 1 - Technical");
        round1.setRoundType("TECHNICAL_INTERVIEW");
        round1.setResultsPublished(true);
        round1 = roundRepository.save(round1);

        round2 = new DriveRound();
        round2.setDrive(drive);
        round2.setRoundSequence(2);
        round2.setName("Round 2 - HR");
        round2.setRoundType("HR_INTERVIEW");
        round2.setResultsPublished(false);
        round2 = roundRepository.save(round2);

        DriveApplication app1 = new DriveApplication();
        app1.setDrive(drive);
        app1.setStudent(student1);
        app1.setStatus("APPLIED");
        app1.setCriteriaVersion(1);
        app1.setAcademicVersion(1L);
        applicationRepository.save(app1);

        DriveApplication app2 = new DriveApplication();
        app2.setDrive(drive);
        app2.setStudent(student2);
        app2.setStatus("APPLIED");
        app2.setCriteriaVersion(1);
        app2.setAcademicVersion(1L);
        applicationRepository.save(app2);

        DriveRoundResult res1 = new DriveRoundResult();
        res1.setRound(round1);
        res1.setStudent(student1);
        res1.setStatus("QUALIFIED");
        res1.setScore("85");
        roundResultRepository.save(res1);

        DriveRoundResult res2 = new DriveRoundResult();
        res2.setRound(round1);
        res2.setStudent(student2);
        res2.setStatus("QUALIFIED");
        res2.setScore("88");
        roundResultRepository.save(res2);

        roomA = new InterviewRoom();
        roomA.setName("Room 101-" + now);
        roomA.setBuilding("Academic Block");
        roomA.setCapacity(2);
        roomA.setActive(true);
        roomA = roomRepository.save(roomA);

        roomB = new InterviewRoom();
        roomB.setName("Room 102-" + now);
        roomB.setBuilding("Academic Block");
        roomB.setCapacity(2);
        roomB.setActive(true);
        roomB = roomRepository.save(roomB);

        panel = new InterviewPanel();
        panel.setName("Panel Alpha-" + now);
        panel.setDrive(drive);
        panel.setRound(round2);
        panel.setActive(true);
        panel = panelRepository.save(panel);

        memberA = new InterviewPanelMember();
        memberA.setPanel(panel);
        memberA.setName("Dr. Robert Smith");
        memberA.setEmail("robert.smith." + now + "@tech.org");
        memberA.setActive(true);
        memberA = panelMemberRepository.save(memberA);

        memberB = new InterviewPanelMember();
        memberB.setPanel(panel);
        memberB.setName("Dr. Jane Doe");
        memberB.setEmail("jane.doe." + now + "@tech.org");
        memberB.setActive(true);
        memberB = panelMemberRepository.save(memberB);

        // Availability covering the day: 08:00 to 19:00
        LocalDateTime dayStart = LocalDateTime.of(2026, 11, 10, 8, 0, 0);
        LocalDateTime dayEnd = LocalDateTime.of(2026, 11, 10, 19, 0, 0);

        InterviewAvailabilitySlot slotA = new InterviewAvailabilitySlot();
        slotA.setPanelMember(memberA);
        slotA.setStartTime(dayStart);
        slotA.setEndTime(dayEnd);
        slotA.setActive(true);
        availabilitySlotRepository.save(slotA);

        InterviewAvailabilitySlot slotB = new InterviewAvailabilitySlot();
        slotB.setPanelMember(memberB);
        slotB.setStartTime(dayStart);
        slotB.setEndTime(dayEnd);
        slotB.setActive(true);
        availabilitySlotRepository.save(slotB);
    }

    @Test
    @DisplayName("Concurrency: Two concurrent requests allocating the same room at the same time: exactly one succeeds")
    void concurrentSameRoom_AtMostOneSucceeds() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 10, 0, 0);
        LocalDateTime end = start.plusMinutes(30);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student1.getId(),
                panel.getId(), memberA.getId(), roomA.getId(),
                start, end, "Interview 1"
        );

        CreateAllocationRequest req2 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student2.getId(),
                panel.getId(), memberB.getId(), roomA.getId(), // Same room!
                start, end, "Interview 2"
        );

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        Runnable task1 = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req1, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (SchedulingConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        };

        Runnable task2 = () -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req2, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (SchedulingConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        };

        executor.submit(task1);
        executor.submit(task2);

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown(); // Fire simultaneously
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).isEmpty();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        // Verify persisted DB state: exactly 1 allocation exists for roomA
        List<InterviewAllocation> persisted = allocationRepository.findOverlappingRoomAllocations(roomA.getId(), start, end, null);
        assertThat(persisted).hasSize(1);
    }

    @Test
    @DisplayName("Concurrency: Two concurrent requests allocating the same student at the same time: exactly one succeeds")
    void concurrentSameStudent_AtMostOneSucceeds() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 11, 0, 0);
        LocalDateTime end = start.plusMinutes(30);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student1.getId(),
                panel.getId(), memberA.getId(), roomA.getId(),
                start, end, "Interview Student 1 - Room A"
        );

        CreateAllocationRequest req2 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student1.getId(), // Same student, different room/member!
                panel.getId(), memberB.getId(), roomB.getId(),
                start, end, "Interview Student 1 - Room B"
        );

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req1, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (SchedulingConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req2, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (SchedulingConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).isEmpty();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        List<InterviewAllocation> persisted = allocationRepository.findOverlappingStudentAllocations(student1.getId(), start, end, null);
        assertThat(persisted).hasSize(1);
    }

    @Test
    @DisplayName("Concurrency: Two concurrent requests allocating the same panel member at the same time: exactly one succeeds")
    void concurrentSamePanelMember_AtMostOneSucceeds() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 14, 0, 0);
        LocalDateTime end = start.plusMinutes(30);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student1.getId(),
                panel.getId(), memberA.getId(), roomA.getId(),
                start, end, "Member A with Student 1"
        );

        CreateAllocationRequest req2 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student2.getId(),
                panel.getId(), memberA.getId(), roomB.getId(), // Same interviewer!
                start, end, "Member A with Student 2"
        );

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req1, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (SchedulingConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req2, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (SchedulingConflictException e) {
                conflictCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).isEmpty();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);

        List<InterviewAllocation> persisted = allocationRepository.findOverlappingMemberAllocations(memberA.getId(), start, end, null);
        assertThat(persisted).hasSize(1);
    }

    @Test
    @DisplayName("Concurrency: Adjacent non-overlapping requests for same room both succeed")
    void concurrentAdjacentIntervals_BothSucceed() throws Exception {
        LocalDateTime start1 = LocalDateTime.of(2026, 11, 10, 15, 0, 0);
        LocalDateTime end1 = start1.plusMinutes(30); // 15:00 - 15:30

        LocalDateTime start2 = end1; // 15:30 - 16:00 (adjacent)
        LocalDateTime end2 = start2.plusMinutes(30);

        CreateAllocationRequest req1 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student1.getId(),
                panel.getId(), memberA.getId(), roomA.getId(),
                start1, end1, "Slot 1"
        );

        CreateAllocationRequest req2 = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student2.getId(),
                panel.getId(), memberB.getId(), roomA.getId(), // Same room, adjacent time!
                start2, end2, "Slot 2"
        );

        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);

        AtomicInteger successCount = new AtomicInteger(0);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req1, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        });

        executor.submit(() -> {
            readyLatch.countDown();
            try {
                startLatch.await();
                allocationService.executeAllocateInterview(req2, tpoUser.getEmail());
                successCount.incrementAndGet();
            } catch (Throwable t) {
                errors.add(t);
            }
        });

        assertThat(readyLatch.await(5, TimeUnit.SECONDS)).isTrue();
        startLatch.countDown();
        executor.shutdown();
        assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        assertThat(errors).isEmpty();
        assertThat(successCount.get()).isEqualTo(2);

        List<InterviewAllocation> persisted = allocationRepository.findByRoundIdWithDetails(round2.getId());
        assertThat(persisted).hasSize(2);
    }

    @Test
    @DisplayName("Concurrency: Bounded retry succeeds under retry mechanism when acquiring lock")
    void allocateInterviewWithRetry_ExecutesSuccessfully() {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 16, 0, 0);
        LocalDateTime end = start.plusMinutes(30);

        CreateAllocationRequest req = new CreateAllocationRequest(
                drive.getId(), round2.getId(), student1.getId(),
                panel.getId(), memberA.getId(), roomA.getId(),
                start, end, "Retry test interview"
        );

        AllocationResponse response = allocationService.allocateInterviewWithRetry(req, tpoUser.getEmail());
        assertThat(response).isNotNull();
        assertThat(response.id()).isNotNull();
        assertThat(response.status()).isEqualTo("SCHEDULED");
    }
}
