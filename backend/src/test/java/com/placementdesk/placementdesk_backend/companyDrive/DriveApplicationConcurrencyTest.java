package com.placementdesk.placementdesk_backend.companyDrive;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.VerifiedAcademicSnapshot;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.VerifiedAcademicSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveApplicationService;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeSelection;
import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeVersion;
import com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeSelectionRepository;
import com.placementdesk.placementdesk_backend.studentResume.repository.StudentResumeVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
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
public class DriveApplicationConcurrencyTest {

    @Autowired
    private DriveApplicationService driveApplicationService;

    @Autowired
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private DriveApplicationAuditLogRepository auditLogRepository;

    @Autowired
    private DriveDraftRepository driveRepository;

    @Autowired
    private DriveCriteriaSnapshotRepository snapshotRepository;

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
    private VerifiedAcademicSnapshotRepository academicSnapshotRepository;

    @Autowired
    private StudentResumeVersionRepository resumeVersionRepository;

    @Autowired
    private StudentResumeSelectionRepository resumeSelectionRepository;

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;
    private User student;
    private User tpo;
    private DriveDraft drive;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        auditLogRepository.deleteAll();
        applicationRepository.deleteAll();
        snapshotRepository.deleteAll();
        driveRepository.deleteAll();
        resumeSelectionRepository.deleteAll();
        resumeVersionRepository.deleteAll();
        academicSnapshotRepository.deleteAll();
        academicRecordRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();

        Role studentRole = roleRepository.findByName("STUDENT")
                .orElseGet(() -> {
                    Role r = new Role();
                    r.setName("STUDENT");
                    return roleRepository.save(r);
                });

        Role tpoRole = roleRepository.findByName("TPO")
                .orElseGet(() -> {
                    Role r = new Role();
                    r.setName("TPO");
                    return roleRepository.save(r);
                });

        long now = System.currentTimeMillis();

        tpo = new User();
        tpo.setEmail("tpo.applyconc." + now + "@test.edu");
        tpo.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        tpo.setRole(tpoRole);
        tpo.setAccountState("APPROVED");
        tpo = userRepository.save(tpo);

        student = new User();
        student.setEmail("student.applyconc." + now + "@test.edu");
        student.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        student.setRole(studentRole);
        student.setAccountState("APPROVED");
        student = userRepository.save(student);

        StudentProfile profile = new StudentProfile();
        profile.setUser(student);
        profile.setFullName("Concurrent Applicant");
        profile.setRollNumber("APPCONC-" + now);
        profile.setBranch("CSE");
        profile.setBatch("2026");
        profile.setPhoneNumber("9876543210");
        profile.setProfileState(ProfileState.SUBMITTED);
        profile = profileRepository.save(profile);

        AcademicRecord academicRecord = new AcademicRecord();
        academicRecord.setStudentProfile(profile);
        academicRecord.setCgpa(new BigDecimal("9.20"));
        academicRecord.setBacklogCount(0);
        academicRecord.setGapYears(0);
        academicRecord.setTenthPercentage(new BigDecimal("92.00"));
        academicRecord.setTwelfthPercentage(new BigDecimal("90.00"));
        academicRecord.setStatus(AcademicVerificationStatus.VERIFIED);
        academicRecord.setSubmittedAt(LocalDateTime.now());
        academicRecord.setSubmissionVersion(1L);
        academicRecord.setLockVersion(0L);
        academicRecord = academicRecordRepository.save(academicRecord);

        VerifiedAcademicSnapshot academicSnapshot = new VerifiedAcademicSnapshot(
                academicRecord,
                tpo,
                LocalDateTime.now()
        );
        academicSnapshotRepository.save(academicSnapshot);

        StudentResumeVersion resume = new StudentResumeVersion(
                profile,
                1,
                "resumes/" + now + ".pdf",
                "resume.pdf",
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
                2048L,
                student
        );
        resume = resumeVersionRepository.save(resume);

        StudentResumeSelection selection = new StudentResumeSelection(
                profile.getId(),
                resume.getId(),
                LocalDateTime.now()
        );
        resumeSelectionRepository.save(selection);

        Company company = new Company();
        company.setName("Acme Concurrency Corp " + now);
        company.setWebsite("https://acme-concurrency.example.com");
        company.setSector("Technology");
        company.setLocation("Bangalore");
        company = companyRepository.save(company);

        drive = new DriveDraft();
        drive.setCompany(company);
        drive.setTitle("Software Engineer Campus Drive");
        drive.setRole("SDE");
        drive.setEligibleBatch("2026");
        drive.setEligibleBranches("CSE");
        drive.setMinimumCgpa(new BigDecimal("7.00"));
        drive.setMaximumBacklogs(0);
        drive.setPackageLpa(new BigDecimal("14.00"));
        drive.setStatus("PUBLISHED");
        drive.setApplicationDeadline(LocalDateTime.now().plusDays(7));
        drive = driveRepository.save(drive);

        DriveCriteriaSnapshot snapshot = new DriveCriteriaSnapshot(
                drive,
                1,
                "2026",
                "CSE",
                new BigDecimal("7.00"),
                0,
                LocalDateTime.now().plusDays(7),
                tpo
        );
        snapshotRepository.save(snapshot);
    }

    @Test
    @DisplayName("T55: Concurrent same-student same-drive applications allow exactly one winner and one clean conflict loser")
    void concurrentApply_SameStudent_OnlyOnePersists() throws Exception {
        int threadCount = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CyclicBarrier barrier = new CyclicBarrier(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        List<DriveApplicationResponse> successes = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    barrier.await(5, TimeUnit.SECONDS);
                    DriveApplicationResponse response = driveApplicationService.apply(drive.getId(), student.getEmail());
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

        // Verify the losing thread receives the established conflict exception
        Throwable conflictError = errors.get(0);
        assertThat(conflictError)
                .matches(e -> e instanceof IllegalStateException || e instanceof DataIntegrityViolationException);
        assertThat(conflictError.getMessage().toLowerCase())
                .containsAnyOf("already applied", "uq_drive_application_student", "duplicate");

        // Verify final database state: exactly ONE application persists
        List<DriveApplication> applications = applicationRepository.findByStudent_IdOrderByAppliedAtDesc(student.getId());
        assertThat(applications).hasSize(1);
        assertThat(applications.get(0).getDrive().getId()).isEqualTo(drive.getId());
        assertThat(applications.get(0).getStatus()).isEqualTo("SUBMITTED");

        // Verify audit log has exactly one APPLIED record
        List<DriveApplicationAuditLog> auditLogs = auditLogRepository.findByApplication_IdOrderByCreatedAtAsc(applications.get(0).getId());
        assertThat(auditLogs).hasSize(1);
        assertThat(auditLogs.get(0).getEventType()).isEqualTo("APPLIED");
    }

    @Test
    @DisplayName("T55: Concurrent apply via REST endpoint returns 409 Conflict for loser and never 500 Internal Server Error")
    void concurrentApply_ViaRestEndpoint_Returns409ConflictAndNever500() throws Exception {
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
                            post("/api/student/drives/" + drive.getId() + "/applications")
                                    .with(user(student.getEmail()).roles("STUDENT"))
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

        // Exactly one application in database
        assertThat(applicationRepository.count()).isEqualTo(1);
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        auditLogRepository.deleteAll();
        applicationRepository.deleteAll();
        snapshotRepository.deleteAll();
        driveRepository.deleteAll();
        resumeSelectionRepository.deleteAll();
        resumeVersionRepository.deleteAll();
        academicSnapshotRepository.deleteAll();
        academicRecordRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();
        roleRepository.deleteAll();
    }
}
