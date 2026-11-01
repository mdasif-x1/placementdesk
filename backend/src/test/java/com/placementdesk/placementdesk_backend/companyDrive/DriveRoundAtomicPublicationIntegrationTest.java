package com.placementdesk.placementdesk_backend.companyDrive;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundPreviewResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplicationAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationAuditLogRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository;
import com.placementdesk.placementdesk_backend.notification.service.JobQueueService;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class DriveRoundAtomicPublicationIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private StudentProfileRepository profileRepository;

    @Autowired
    private AcademicRecordRepository academicRecordRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DriveDraftRepository driveRepository;

    @Autowired
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private DriveRoundRepository driveRoundRepository;

    @Autowired
    private DriveRoundResultRepository roundResultRepository;

    @Autowired
    private JobQueueRepository jobQueueRepository;

    @Autowired
    private JobQueueService jobQueueService;

    @Autowired
    private DriveRoundService driveRoundService;

    @Autowired
    private DriveApplicationAuditLogRepository driveApplicationAuditLogRepository;

    @Autowired
    private DriveRoundAuditLogRepository driveRoundAuditLogRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private User tpo;
    private User student1;
    private User student2;
    private DriveDraft drive;
    private DriveRound round1;

    @BeforeEach
    void setUp() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.executeWithoutResult(status -> {
            jobQueueRepository.deleteAll();
            driveApplicationAuditLogRepository.deleteAll();
            driveRoundAuditLogRepository.deleteAll();
            applicationRepository.deleteAll();
            roundResultRepository.deleteAll();
            driveRoundRepository.deleteAll();
            driveRepository.deleteAll();
            companyRepository.deleteAll();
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

            tpo = new User();
            tpo.setEmail("tpo.drivepub." + System.currentTimeMillis() + "@test.edu");
            tpo.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
            tpo.setRole(tpoRole);
            tpo.setAccountState("APPROVED");
            tpo = userRepository.save(tpo);

            student1 = new User();
            student1.setEmail("student1.drivepub." + System.currentTimeMillis() + "@test.edu");
            student1.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
            student1.setRole(studentRole);
            student1.setAccountState("APPROVED");
            student1 = userRepository.save(student1);

            student2 = new User();
            student2.setEmail("student2.drivepub." + System.currentTimeMillis() + "@test.edu");
            student2.setPasswordHash("$2a$10$dummyHashForTestingPurposesOnly12345678901234567890");
            student2.setRole(studentRole);
            student2.setAccountState("APPROVED");
            student2 = userRepository.save(student2);

            StudentProfile prof1 = new StudentProfile();
            prof1.setUser(student1);
            prof1.setFullName("Aarav DrivePub");
            prof1.setRollNumber("DPUB-" + System.currentTimeMillis() + "-01");
            prof1.setBranch("CSE");
            prof1.setBatch("2026");
            prof1.setProfileState(ProfileState.SUBMITTED);
            prof1 = profileRepository.save(prof1);

            StudentProfile prof2 = new StudentProfile();
            prof2.setUser(student2);
            prof2.setFullName("Diya DrivePub");
            prof2.setRollNumber("DPUB-" + System.currentTimeMillis() + "-02");
            prof2.setBranch("IT");
            prof2.setBatch("2026");
            prof2.setProfileState(ProfileState.SUBMITTED);
            prof2 = profileRepository.save(prof2);

            AcademicRecord ar1 = new AcademicRecord();
            ar1.setStudentProfile(prof1);
            ar1.setCgpa(new BigDecimal("8.80"));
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
            ar2.setCgpa(new BigDecimal("8.40"));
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
            company.setName("TechCorp DrivePub " + System.currentTimeMillis());
            company.setWebsite("https://techcorp-drivepub.example.com");
            company.setSector("Information Technology");
            company.setLocation("Bangalore");
            company = companyRepository.save(company);

            drive = new DriveDraft();
            drive.setCompany(company);
            drive.setTitle("DrivePub SDE Drive");
            drive.setRole("SDE-1");
            drive.setEligibleBatch("2026");
            drive.setEligibleBranches("CSE,IT");
            drive.setMinimumCgpa(new BigDecimal("7.00"));
            drive.setMaximumBacklogs(0);
            drive.setPackageLpa(new BigDecimal("12.00"));
            drive.setStatus("PUBLISHED");
            drive.setApplicationDeadline(LocalDateTime.now().plusDays(10));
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

            round1 = new DriveRound(
                    drive, 1, "DrivePub Coding Round", "ONLINE_TEST",
                    "DSA Assessment", "PREREQUISITE_NONE"
            );
            round1 = driveRoundRepository.save(round1);
        });
    }

    @Test
    @DisplayName("T28 Real Optimistic Locking: Competing update on stale version triggers ObjectOptimisticLockingFailureException")
    void optimisticLocking_CompetingUpdate_TriggersRealOptimisticLockException() {
        TransactionTemplate tx1 = new TransactionTemplate(transactionManager);
        tx1.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        // Session A loads round1 (version 0)
        DriveRound sessionA = driveRoundRepository.findById(round1.getId()).orElseThrow();
        assertThat(sessionA.getVersion()).isEqualTo(0L);

        // Session B loads round1 (version 0)
        DriveRound sessionB = driveRoundRepository.findById(round1.getId()).orElseThrow();
        assertThat(sessionB.getVersion()).isEqualTo(0L);

        // Session A updates and saves -> increments version to 1 in DB
        tx1.executeWithoutResult(status -> {
            sessionA.setName("Updated By Session A");
            driveRoundRepository.saveAndFlush(sessionA);
        });

        DriveRound afterA = driveRoundRepository.findById(round1.getId()).orElseThrow();
        assertThat(afterA.getVersion()).isEqualTo(1L);

        // Session B now attempts to update with its stale instance (version 0)
        // Hibernate must detect the version mismatch and throw ObjectOptimisticLockingFailureException!
        assertThatThrownBy(() -> {
            tx1.executeWithoutResult(status -> {
                sessionB.setName("Updated By Session B");
                driveRoundRepository.saveAndFlush(sessionB);
            });
        }).isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }

    @Test
    @DisplayName("T27 & T28: getRoundPreview derives mathematically consistent participant and status distribution")
    void getRoundPreview_MathematicalConsistency() {
        // Record results: 1 QUALIFIED, 1 REJECTED
        RecordRoundResultRequest r1 = new RecordRoundResultRequest(student1.getId(), "QUALIFIED", "95", "Optimal complexity");
        RecordRoundResultRequest r2 = new RecordRoundResultRequest(student2.getId(), "REJECTED", "45", "Incomplete solutions");
        driveRoundService.recordResults(drive.getId(), round1.getId(), List.of(r1, r2), tpo.getEmail());

        RoundPreviewResponse preview = driveRoundService.getRoundPreview(drive.getId(), round1.getId());

        assertThat(preview.roundId()).isEqualTo(round1.getId());
        assertThat(preview.roundSequence()).isEqualTo(1);
        assertThat(preview.totalParticipants()).isEqualTo(2);
        assertThat(preview.evaluatedCount()).isEqualTo(2);
        assertThat(preview.unevaluatedCount()).isEqualTo(0);
        assertThat(preview.shortlistedCount()).isEqualTo(1);
        assertThat(preview.rejectedCount()).isEqualTo(1);
        assertThat(preview.onHoldCount()).isEqualTo(0);

        // Mathematical check: evaluated + unevaluated == total
        assertThat(preview.evaluatedCount() + preview.unevaluatedCount()).isEqualTo(preview.totalParticipants());
        assertThat(preview.shortlistedCount() + preview.rejectedCount() + preview.onHoldCount() + preview.attendedCount() + preview.absentCount())
                .isEqualTo(preview.evaluatedCount());
    }

    @Test
    @DisplayName("T28 Atomic Publication: Transaction commits atomically and schedules notifications after commit")
    void publishResults_AtomicPublication_EnqueuesNotificationsAfterCommit() {
        // Record results
        RecordRoundResultRequest r1 = new RecordRoundResultRequest(student1.getId(), "QUALIFIED", "95", "Selected");
        RecordRoundResultRequest r2 = new RecordRoundResultRequest(student2.getId(), "REJECTED", "40", "Eliminated");
        driveRoundService.recordResults(drive.getId(), round1.getId(), List.of(r1, r2), tpo.getEmail());

        long jobsBefore = jobQueueRepository.count();

        // Perform publication
        DriveRoundResponse response = driveRoundService.publishRoundResults(drive.getId(), round1.getId(), tpo.getEmail());

        assertThat(response.resultsPublished()).isTrue();
        assertThat(response.status()).isEqualTo("COMPLETED");

        // Verify that after commit, email jobs were enqueued for participants
        long jobsAfter = jobQueueRepository.count();
        assertThat(jobsAfter).isGreaterThan(jobsBefore);

        // Verify application status was updated
        DriveApplication app1 = applicationRepository.findByDrive_IdAndStudent_Id(drive.getId(), student1.getId()).orElseThrow();
        assertThat(app1.getStatus()).isEqualTo("SHORTLISTED");

        DriveApplication app2 = applicationRepository.findByDrive_IdAndStudent_Id(drive.getId(), student2.getId()).orElseThrow();
        assertThat(app2.getStatus()).isEqualTo("REJECTED");

        // Verify DriveApplicationAuditLog records status change events
        List<DriveApplicationAuditLog> app1Audits = driveApplicationAuditLogRepository.findByApplication_IdOrderByCreatedAtAsc(app1.getId());
        assertThat(app1Audits).isNotEmpty();
        DriveApplicationAuditLog latestAudit = app1Audits.get(app1Audits.size() - 1);
        assertThat(latestAudit.getEventType()).isEqualTo("STATUS_CHANGE");
        assertThat(latestAudit.getFromStatus()).isEqualTo("SUBMITTED");
        assertThat(latestAudit.getToStatus()).isEqualTo("SHORTLISTED");
        assertThat(latestAudit.getReason()).contains("QUALIFIED");
    }

    @Test
    @DisplayName("T28 Atomicity: Simulating rollback aborts publication without leaving partial published state")
    void publishResults_RollbackSimulation_LeavesNoPartialState() {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        // Record 1 result
        RecordRoundResultRequest r1 = new RecordRoundResultRequest(student1.getId(), "QUALIFIED", "95", "Selected");
        driveRoundService.recordResults(drive.getId(), round1.getId(), List.of(r1), tpo.getEmail());

        long jobsBefore = jobQueueRepository.count();

        // Simulate crash/rollback inside publication transaction
        assertThatThrownBy(() -> {
            tx.executeWithoutResult(status -> {
                driveRoundService.publishRoundResults(drive.getId(), round1.getId(), tpo.getEmail());
                throw new RuntimeException("Simulated catastrophic crash before commit");
            });
        }).hasMessageContaining("Simulated catastrophic crash before commit");

        // Verify that round1 is NOT published
        DriveRound roundAfterCrash = driveRoundRepository.findById(round1.getId()).orElseThrow();
        assertThat(roundAfterCrash.isResultsPublished()).isFalse();

        // Verify that candidate application status was NOT changed (rolled back to SUBMITTED)
        DriveApplication app1AfterCrash = applicationRepository.findByDrive_IdAndStudent_Id(drive.getId(), student1.getId()).orElseThrow();
        assertThat(app1AfterCrash.getStatus()).isEqualTo("SUBMITTED");

        // Verify that NO application audit log was committed for publication
        List<DriveApplicationAuditLog> app1AuditsAfterCrash = driveApplicationAuditLogRepository.findByApplication_IdOrderByCreatedAtAsc(app1AfterCrash.getId());
        assertThat(app1AuditsAfterCrash).isEmpty();

        // Verify that NO jobs were queued because transaction was aborted
        long jobsAfter = jobQueueRepository.count();
        assertThat(jobsAfter).isEqualTo(jobsBefore);
    }

    @AfterEach
    void tearDown() {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.executeWithoutResult(status -> {
            jobQueueRepository.deleteAll();
            driveApplicationAuditLogRepository.deleteAll();
            driveRoundAuditLogRepository.deleteAll();
            applicationRepository.deleteAll();
            roundResultRepository.deleteAll();
            driveRoundRepository.deleteAll();
            driveRepository.deleteAll();
            companyRepository.deleteAll();
            academicRecordRepository.deleteAll();
            profileRepository.deleteAll();
            userRepository.deleteAll();
        });
    }
}
