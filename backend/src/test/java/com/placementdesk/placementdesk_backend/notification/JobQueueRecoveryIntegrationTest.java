package com.placementdesk.placementdesk_backend.notification;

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
import com.placementdesk.placementdesk_backend.notification.service.DurableJobRunner;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

@SpringBootTest
@ActiveProfiles("test")
public class JobQueueRecoveryIntegrationTest {

    @Autowired
    private DurableJobRunner jobRunner;

    @Autowired
    private JobQueueRepository jobQueueRepository;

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

    @MockitoBean
    private JavaMailSender mailSender;

    private User tpo;
    private User student;
    private DriveDraft drive;
    private DriveRound round;

    @BeforeEach
    void setUp() {
        jobQueueRepository.deleteAll();
        roundAuditLogRepository.deleteAll();
        roundResultRepository.deleteAll();
        driveRoundRepository.deleteAll();
        applicationAuditLogRepository.deleteAll();
        applicationRepository.deleteAll();
        driveRepository.deleteAll();
        companyRepository.deleteAll();
        academicRecordRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();

        // Default mock behavior for JavaMailSender
        MimeMessage mockMime = mock(MimeMessage.class);
        doAnswer(inv -> mockMime).when(mailSender).createMimeMessage();
        doNothing().when(mailSender).send(any(MimeMessage.class));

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
        tpo.setEmail("tpo.recovery." + now + "@test.edu");
        tpo.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        tpo.setRole(tpoRole);
        tpo.setAccountState("APPROVED");
        tpo = userRepository.save(tpo);

        student = new User();
        student.setEmail("student.recovery." + now + "@test.edu");
        student.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
        student.setRole(studentRole);
        student.setAccountState("APPROVED");
        student = userRepository.save(student);

        StudentProfile profile = new StudentProfile();
        profile.setUser(student);
        profile.setFullName("Recovery Candidate");
        profile.setRollNumber("REC-" + now);
        profile.setBranch("CSE");
        profile.setBatch("2026");
        profile.setProfileState(ProfileState.SUBMITTED);
        profile = profileRepository.save(profile);

        AcademicRecord record = new AcademicRecord();
        record.setStudentProfile(profile);
        record.setCgpa(new BigDecimal("8.75"));
        record.setBacklogCount(0);
        record.setGapYears(0);
        record.setTenthPercentage(new BigDecimal("90.00"));
        record.setTwelfthPercentage(new BigDecimal("88.00"));
        record.setStatus(AcademicVerificationStatus.VERIFIED);
        record.setSubmittedAt(LocalDateTime.now());
        record.setSubmissionVersion(1L);
        record.setLockVersion(0L);
        academicRecordRepository.save(record);

        Company company = new Company();
        company.setName("Recovery Corp " + now);
        company.setWebsite("https://recovery.example.com");
        company.setSector("IT");
        company.setLocation("Pune");
        company = companyRepository.save(company);

        drive = new DriveDraft();
        drive.setCompany(company);
        drive.setTitle("Job Recovery Test Drive");
        drive.setRole("SDE");
        drive.setEligibleBatch("2026");
        drive.setEligibleBranches("CSE");
        drive.setMinimumCgpa(new BigDecimal("7.00"));
        drive.setMaximumBacklogs(0);
        drive.setPackageLpa(new BigDecimal("10.00"));
        drive.setStatus("IN_PROGRESS");
        drive = driveRepository.save(drive);

        DriveApplication application = new DriveApplication();
        application.setDrive(drive);
        application.setStudent(student);
        application.setCriteriaVersion(1);
        application.setAcademicVersion(1L);
        application.setStatus("SUBMITTED");
        applicationRepository.save(application);

        round = new DriveRound(
                drive, 1, "Technical Round", "TECHNICAL_INTERVIEW",
                "Technical Assessment", "PREREQUISITE_NONE"
        );
        round.setResultsPublished(false);
        round.setStatus("IN_PROGRESS");
        round = driveRoundRepository.save(round);

        RecordRoundResultRequest res = new RecordRoundResultRequest(student.getId(), "QUALIFIED", "88", "Strong fundamentals");
        driveRoundService.recordResults(drive.getId(), round.getId(), List.of(res), tpo.getEmail());
    }

    @Test
    @DisplayName("T55: Successful background job marks job COMPLETED in database")
    void successfulJobExecution_MarksJobCompleted() {
        JobQueue job = new JobQueue(
                "EMAIL",
                "{\"to\":\"" + student.getEmail() + "\",\"subject\":\"Hello\",\"body\":\"Test message\"}",
                Instant.now().minusSeconds(10)
        );
        job = jobQueueRepository.save(job);

        jobRunner.processCandidateJob(job.getId());

        JobQueue completedJob = jobQueueRepository.findById(job.getId()).orElseThrow();
        assertThat(completedJob.getStatus()).isEqualTo("COMPLETED");
        assertThat(completedJob.getLockedBy()).isNull();
        assertThat(completedJob.getLockedUntil()).isNull();
        assertThat(completedJob.getAttempts()).isEqualTo(1);
        assertThat(completedJob.getLastError()).isNull();
    }

    @Test
    @DisplayName("T55: Transient failure reschedules job with backoff and increments attempt count")
    void transientJobFailure_ReschedulesWithBackoff() {
        doThrow(new MailSendException("SMTP connection timed out temporarily"))
                .when(mailSender).send(any(MimeMessage.class));

        JobQueue job = new JobQueue(
                "EMAIL",
                "{\"to\":\"" + student.getEmail() + "\",\"subject\":\"Hello\",\"body\":\"Test message\"}",
                Instant.now().minusSeconds(10)
        );
        job = jobQueueRepository.save(job);

        jobRunner.processCandidateJob(job.getId());

        JobQueue reschedJob = jobQueueRepository.findById(job.getId()).orElseThrow();
        assertThat(reschedJob.getStatus()).isEqualTo("PENDING");
        assertThat(reschedJob.getAttempts()).isEqualTo(1);
        assertThat(reschedJob.getLastError()).contains("SMTP connection timed out temporarily");
        assertThat(reschedJob.getRunAfter()).isAfter(Instant.now());
        assertThat(reschedJob.getLockedBy()).isNull();
    }

    @Test
    @DisplayName("T55: Repeated failure reaching maxAttempts transitions job to FAILED status")
    void repeatedJobFailure_TransitionsToFailedWhenMaxAttemptsReached() {
        doThrow(new MailSendException("Permanent delivery failure"))
                .when(mailSender).send(any(MimeMessage.class));

        JobQueue job = new JobQueue(
                "EMAIL",
                "{\"to\":\"" + student.getEmail() + "\",\"subject\":\"Hello\",\"body\":\"Test message\"}",
                Instant.now().minusSeconds(10)
        );
        job.setAttempts(4); // 4 prior attempts; this will be attempt 5 (maxAttempts)
        job = jobQueueRepository.save(job);

        jobRunner.processCandidateJob(job.getId());

        JobQueue failedJob = jobQueueRepository.findById(job.getId()).orElseThrow();
        assertThat(failedJob.getStatus()).isEqualTo("FAILED");
        assertThat(failedJob.getAttempts()).isEqualTo(5);
        assertThat(failedJob.getLastError()).contains("Permanent delivery failure");
        assertThat(failedJob.getLockedBy()).isNull();
    }

    @Test
    @DisplayName("T55 Critical Invariant: Background job failure does NOT roll back an already committed user action")
    void backgroundJobFailure_DoesNotRollbackCommittedUserAction() {
        // Step 1: Simulate mail sender failure
        doThrow(new MailSendException("Mail server down"))
                .when(mailSender).send(any(MimeMessage.class));

        // Step 2: User action commits: TPO publishes round results
        DriveRoundResponse publishResponse = driveRoundService.publishRoundResults(drive.getId(), round.getId(), tpo.getEmail());
        assertThat(publishResponse.resultsPublished()).isTrue();
        assertThat(publishResponse.status()).isEqualTo("COMPLETED");

        // Verify that the notification job was queued
        List<JobQueue> jobs = jobQueueRepository.findAll();
        assertThat(jobs).hasSize(1);
        JobQueue enqueuedJob = jobs.get(0);
        assertThat(enqueuedJob.getStatus()).isEqualTo("PENDING");

        // Step 3: Run the background job runner (which fails because mail server is down)
        jobRunner.processCandidateJob(enqueuedJob.getId());

        // Step 4: Verify the job failure was recorded independently in job_queue
        JobQueue processedJob = jobQueueRepository.findById(enqueuedJob.getId()).orElseThrow();
        assertThat(processedJob.getStatus()).isEqualTo("PENDING"); // Rescheduled on attempt 1
        assertThat(processedJob.getAttempts()).isEqualTo(1);
        assertThat(processedJob.getLastError()).contains("Mail server down");

        // Step 5: CRITICAL INVARIANT: The committed business records remain persisted!
        DriveRound persistedRound = driveRoundRepository.findById(round.getId()).orElseThrow();
        assertThat(persistedRound.isResultsPublished()).isTrue();
        assertThat(persistedRound.getStatus()).isEqualTo("COMPLETED");

        DriveApplication persistedApp = applicationRepository.findByDrive_IdAndStudent_Id(drive.getId(), student.getId()).orElseThrow();
        assertThat(persistedApp.getStatus()).isEqualTo("SHORTLISTED");
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() {
        jobQueueRepository.deleteAll();
        roundAuditLogRepository.deleteAll();
        roundResultRepository.deleteAll();
        driveRoundRepository.deleteAll();
        applicationAuditLogRepository.deleteAll();
        applicationRepository.deleteAll();
        driveRepository.deleteAll();
        companyRepository.deleteAll();
        academicRecordRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();
        roleRepository.deleteAll();
    }
}
