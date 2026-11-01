package com.placementdesk.placementdesk_backend.companyDrive;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@ActiveProfiles("test")
public class RoundPublicationConcurrencyTest {

    @Autowired
    private DriveRoundService driveRoundService;

    @Autowired
    private DriveRoundRepository driveRoundRepository;

    @Autowired
    private DriveRoundResultRepository roundResultRepository;

    @Autowired
    private DriveRoundAuditLogRepository roundAuditLogRepository;

    @Autowired
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private DriveApplicationAuditLogRepository applicationAuditLogRepository;

    @Autowired
    private DriveDraftRepository driveRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private StudentProfileRepository profileRepository;

    @Autowired
    private AcademicRecordRepository academicRecordRepository;

    @Autowired
    private com.placementdesk.placementdesk_backend.academicVerification.repository.VerifiedAcademicSnapshotRepository academicSnapshotRepository;

    @Autowired
    private com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository snapshotRepository;

    @Autowired
    private com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeSelectionRepository resumeSelectionRepository;

    @Autowired
    private com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeVersionRepository resumeVersionRepository;

    @Autowired
    private JobQueueRepository jobQueueRepository;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private User tpo;
    private User student1;
    private User student2;
    private DriveDraft drive;
    private DriveRound round;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        jobQueueRepository.deleteAll();
        roundAuditLogRepository.deleteAll();
        roundResultRepository.deleteAll();
        driveRoundRepository.deleteAll();
        applicationAuditLogRepository.deleteAll();
        applicationRepository.deleteAll();
        snapshotRepository.deleteAll();
        driveRepository.deleteAll();
        companyRepository.deleteAll();
        resumeSelectionRepository.deleteAll();
        resumeVersionRepository.deleteAll();
        academicSnapshotRepository.deleteAll();
        academicRecordRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();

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

        tpo = new User();
        tpo.setEmail("tpo.roundconc." + now + "@test.edu");
        tpo.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        tpo.setRole(tpoRole);
        tpo.setAccountState("APPROVED");
        tpo = userRepository.save(tpo);

        student1 = new User();
        student1.setEmail("student1.roundconc." + now + "@test.edu");
        student1.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("student2.roundconc." + now + "@test.edu");
        student2.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        StudentProfile prof1 = new StudentProfile();
        prof1.setUser(student1);
        prof1.setFullName("Aarav RoundConc");
        prof1.setRollNumber("RCONC-" + now + "-01");
        prof1.setBranch("CSE");
        prof1.setBatch("2026");
        prof1.setProfileState(ProfileState.SUBMITTED);
        prof1 = profileRepository.save(prof1);

        StudentProfile prof2 = new StudentProfile();
        prof2.setUser(student2);
        prof2.setFullName("Diya RoundConc");
        prof2.setRollNumber("RCONC-" + now + "-02");
        prof2.setBranch("IT");
        prof2.setBatch("2026");
        prof2.setProfileState(ProfileState.SUBMITTED);
        prof2 = profileRepository.save(prof2);

        AcademicRecord ar1 = new AcademicRecord();
        ar1.setStudentProfile(prof1);
        ar1.setCgpa(new BigDecimal("8.50"));
        ar1.setBacklogCount(0);
        ar1.setGapYears(0);
        ar1.setTenthPercentage(new BigDecimal("90.00"));
        ar1.setTwelfthPercentage(new BigDecimal("88.00"));
        ar1.setStatus(AcademicVerificationStatus.VERIFIED);
        ar1.setSubmittedAt(LocalDateTime.now());
        ar1.setSubmissionVersion(1L);
        ar1.setLockVersion(0L);
        academicRecordRepository.save(ar1);

        AcademicRecord ar2 = new AcademicRecord();
        ar2.setStudentProfile(prof2);
        ar2.setCgpa(new BigDecimal("8.20"));
        ar2.setBacklogCount(0);
        ar2.setGapYears(0);
        ar2.setTenthPercentage(new BigDecimal("85.00"));
        ar2.setTwelfthPercentage(new BigDecimal("82.00"));
        ar2.setStatus(AcademicVerificationStatus.VERIFIED);
        ar2.setSubmittedAt(LocalDateTime.now());
        ar2.setSubmissionVersion(1L);
        ar2.setLockVersion(0L);
        academicRecordRepository.save(ar2);

        Company company = new Company();
        company.setName("TechCorp RoundConc " + now);
        company.setWebsite("https://roundconc.example.com");
        company.setSector("IT");
        company.setLocation("Bangalore");
        company = companyRepository.save(company);

        drive = new DriveDraft();
        drive.setCompany(company);
        drive.setTitle("RoundConc Campus Drive");
        drive.setRole("SDE");
        drive.setEligibleBatch("2026");
        drive.setEligibleBranches("CSE,IT");
        drive.setMinimumCgpa(new BigDecimal("7.00"));
        drive.setMaximumBacklogs(0);
        drive.setPackageLpa(new BigDecimal("12.00"));
        drive.setStatus("IN_PROGRESS");
        drive = driveRepository.save(drive);

        DriveApplication app1 = new DriveApplication();
        app1.setDrive(drive);
        app1.setStudent(student1);
        app1.setCriteriaVersion(1);
        app1.setAcademicVersion(1L);
        app1.setStatus("SUBMITTED");
        applicationRepository.save(app1);

        DriveApplication app2 = new DriveApplication();
        app2.setDrive(drive);
        app2.setStudent(student2);
        app2.setCriteriaVersion(1);
        app2.setAcademicVersion(1L);
        app2.setStatus("SUBMITTED");
        applicationRepository.save(app2);

        round = new DriveRound(
                drive, 1, "Round 1 Coding", "ONLINE_TEST",
                "DSA Round", "PREREQUISITE_NONE"
        );
        round.setResultsPublished(false);
        round.setStatus("IN_PROGRESS");
        round = driveRoundRepository.save(round);

        RecordRoundResultRequest r1 = new RecordRoundResultRequest(student1.getId(), "QUALIFIED", "90", "Passed");
        RecordRoundResultRequest r2 = new RecordRoundResultRequest(student2.getId(), "REJECTED", "45", "Failed");
        driveRoundService.recordResults(drive.getId(), round.getId(), List.of(r1, r2), tpo.getEmail());
    }

    @Test
    @DisplayName("T55: Concurrent round publish results allow only one transition, loser receives optimistic or state conflict")
    void concurrentPublish_OnlyOneSucceeds() throws Exception {
        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        List<DriveRoundResponse> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    DriveRoundResponse response = driveRoundService.publishRoundResults(drive.getId(), round.getId(), tpo.getEmail());
                    successes.add(response);
                } catch (Throwable ex) {
                    errors.add(ex);
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(successes).hasSize(1);
        assertThat(errors).hasSize(1);

        Throwable loserException = errors.get(0);
        assertThat(loserException)
                .matches(e -> e instanceof IllegalStateException || e instanceof ObjectOptimisticLockingFailureException);

        // Verify database state: round is published exactly once
        DriveRound updatedRound = driveRoundRepository.findById(round.getId()).orElseThrow();
        assertThat(updatedRound.isResultsPublished()).isTrue();
        assertThat(updatedRound.getStatus()).isEqualTo("COMPLETED");

        // Verify application status changes
        DriveApplication updatedApp1 = applicationRepository.findByDrive_IdAndStudent_Id(drive.getId(), student1.getId()).orElseThrow();
        DriveApplication updatedApp2 = applicationRepository.findByDrive_IdAndStudent_Id(drive.getId(), student2.getId()).orElseThrow();
        assertThat(updatedApp1.getStatus()).isEqualTo("SHORTLISTED");
        assertThat(updatedApp2.getStatus()).isEqualTo("REJECTED");

        // Verify notifications enqueued: exactly 2 notification jobs (1 per candidate), not 4
        List<JobQueue> jobs = jobQueueRepository.findAll();
        assertThat(jobs).hasSize(2);
    }

    @Test
    @DisplayName("T55: Concurrent round publish via REST endpoint returns 409 Conflict for loser and never 500")
    void concurrentPublish_ViaRestEndpoint_Returns409ConflictAndNever500() throws Exception {
        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        AtomicInteger serverErrorCount = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    MvcResult result = mockMvc.perform(
                            post("/api/tpo/drives/" + drive.getId() + "/rounds/" + round.getId() + "/publish")
                                    .with(user(tpo.getEmail()).roles("TPO"))
                                    .with(csrf())
                    ).andReturn();

                    int status = result.getResponse().getStatus();
                    if (status >= 200 && status < 300) {
                        successCount.incrementAndGet();
                    } else if (status == 409) {
                        conflictCount.incrementAndGet();
                    } else if (status >= 500) {
                        serverErrorCount.incrementAndGet();
                    }
                } catch (Exception ex) {
                    serverErrorCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean completed = latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(completed).isTrue();
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);
        assertThat(serverErrorCount.get()).isEqualTo(0);

        DriveRound finalRound = driveRoundRepository.findById(round.getId()).orElseThrow();
        assertThat(finalRound.isResultsPublished()).isTrue();
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        jobQueueRepository.deleteAll();
        roundAuditLogRepository.deleteAll();
        roundResultRepository.deleteAll();
        driveRoundRepository.deleteAll();
        applicationAuditLogRepository.deleteAll();
        applicationRepository.deleteAll();
        snapshotRepository.deleteAll();
        driveRepository.deleteAll();
        companyRepository.deleteAll();
        resumeSelectionRepository.deleteAll();
        resumeVersionRepository.deleteAll();
        academicSnapshotRepository.deleteAll();
        academicRecordRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();
        roleRepository.deleteAll();
    }
}
