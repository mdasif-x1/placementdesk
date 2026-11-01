package com.placementdesk.placementdesk_backend.companyDrive;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CreateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundParticipantResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.RoleRepository;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CoreJourneyCheckpointIntegrationTest {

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
    private DriveDraftRepository driveDraftRepository;

    @Autowired
    private DriveApplicationRepository driveApplicationRepository;

    @Autowired
    private DriveRoundService driveRoundService;

    private User student1;
    private User student2;
    private User tpo;
    private StudentProfile profile1;
    private StudentProfile profile2;
    private DriveDraft drive;

    @BeforeEach
    void setUp() {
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

        tpo = new User();
        tpo.setEmail("tpo.journey." + System.currentTimeMillis() + "@test.com");
        tpo.setPasswordHash("$2a$10$dummyHashValueForTestingOnly1234567890123456789012345");
        tpo.setRole(tpoRole);
        tpo.setAccountState("APPROVED");
        tpo = userRepository.save(tpo);

        student1 = new User();
        student1.setEmail("student1.journey." + System.currentTimeMillis() + "@test.com");
        student1.setPasswordHash("$2a$10$dummyHashValueForTestingOnly1234567890123456789012345");
        student1.setRole(studentRole);
        student1.setAccountState("APPROVED");
        student1 = userRepository.save(student1);

        student2 = new User();
        student2.setEmail("student2.journey." + System.currentTimeMillis() + "@test.com");
        student2.setPasswordHash("$2a$10$dummyHashValueForTestingOnly1234567890123456789012345");
        student2.setRole(studentRole);
        student2.setAccountState("APPROVED");
        student2 = userRepository.save(student2);

        profile1 = new StudentProfile();
        profile1.setUser(student1);
        profile1.setFullName("Aarav Sharma");
        profile1.setRollNumber("ROLL-A-" + System.currentTimeMillis());
        profile1.setBranch("Computer Science");
        profile1.setBatch("2026");
        profile1.setProfileState(ProfileState.SUBMITTED);
        profile1 = profileRepository.save(profile1);

        profile2 = new StudentProfile();
        profile2.setUser(student2);
        profile2.setFullName("Diya Patel");
        profile2.setRollNumber("ROLL-B-" + System.currentTimeMillis());
        profile2.setBranch("Information Technology");
        profile2.setBatch("2026");
        profile2.setProfileState(ProfileState.SUBMITTED);
        profile2 = profileRepository.save(profile2);

        AcademicRecord rec1 = new AcademicRecord();
        rec1.setStudentProfile(profile1);
        rec1.setTenthPercentage(new BigDecimal("91.00"));
        rec1.setTwelfthPercentage(new BigDecimal("88.50"));
        rec1.setCgpa(new BigDecimal("8.75"));
        rec1.setBacklogCount(0);
        rec1.setGapYears(0);
        rec1.setStatus(AcademicVerificationStatus.VERIFIED);
        rec1.setSubmittedAt(LocalDateTime.now());
        rec1.setSubmissionVersion(1L);
        rec1.setLockVersion(0L);
        academicRecordRepository.save(rec1);

        AcademicRecord rec2 = new AcademicRecord();
        rec2.setStudentProfile(profile2);
        rec2.setTenthPercentage(new BigDecimal("85.00"));
        rec2.setTwelfthPercentage(new BigDecimal("84.00"));
        rec2.setCgpa(new BigDecimal("8.10"));
        rec2.setBacklogCount(0);
        rec2.setGapYears(0);
        rec2.setStatus(AcademicVerificationStatus.VERIFIED);
        rec2.setSubmittedAt(LocalDateTime.now());
        rec2.setSubmissionVersion(1L);
        rec2.setLockVersion(0L);
        academicRecordRepository.save(rec2);

        Company company = new Company();
        company.setName("InnovateTech Corp " + System.currentTimeMillis());
        company.setWebsite("https://innovatetech.com");
        company.setSector("Technology");
        company = companyRepository.save(company);

        drive = new DriveDraft();
        drive.setCompany(company);
        drive.setTitle("Cloud Software Engineer");
        drive.setStatus("PUBLISHED");
        drive.setApplicationDeadline(LocalDateTime.now().plusDays(10));
        drive = driveDraftRepository.save(drive);

        DriveApplication app1 = new DriveApplication();
        app1.setDrive(drive);
        app1.setStudent(student1);
        app1.setStatus("SUBMITTED");
        app1.setCriteriaVersion(1);
        app1.setAcademicVersion(1L);
        driveApplicationRepository.save(app1);

        DriveApplication app2 = new DriveApplication();
        app2.setDrive(drive);
        app2.setStudent(student2);
        app2.setStatus("SUBMITTED");
        app2.setCriteriaVersion(1);
        app2.setAcademicVersion(1L);
        driveApplicationRepository.save(app2);
    }

    @Test
    @DisplayName("T25 + T26: End-to-end round progression and qualification prerequisite enforcement")
    void endToEndRoundProgression() {
        // Step 1: Create Round 1
        CreateRoundRequest r1Req = new CreateRoundRequest(
                1, "Online Coding Assessment", "ONLINE_TEST", "Automated DSA evaluation"
        );

        DriveRoundResponse r1 = driveRoundService.createRound(drive.getId(), r1Req, tpo.getEmail());
        assertThat(r1.id()).isNotNull();
        assertThat(r1.roundSequence()).isEqualTo(1);

        // Step 2: Verify Round 1 participants include all applied students
        List<RoundParticipantResponse> r1Participants = driveRoundService.getParticipantsForRound(drive.getId(), r1.id());
        assertThat(r1Participants).hasSize(2);

        // Step 3: Create Round 2
        CreateRoundRequest r2Req = new CreateRoundRequest(
                2, "Technical Interview", "TECHNICAL_INTERVIEW", "System design and algorithms"
        );

        DriveRoundResponse r2 = driveRoundService.createRound(drive.getId(), r2Req, tpo.getEmail());
        assertThat(r2.id()).isNotNull();
        assertThat(r2.roundSequence()).isEqualTo(2);

        // Step 4: Record Round 1 results: student 1 QUALIFIED, student 2 REJECTED
        RecordRoundResultRequest res1 = new RecordRoundResultRequest(
                student1.getId(), "QUALIFIED", "95", "Solved both questions with optimal complexity"
        );
        RecordRoundResultRequest res2 = new RecordRoundResultRequest(
                student2.getId(), "REJECTED", "45", "Time limit exceeded on test 2"
        );

        driveRoundService.recordResults(drive.getId(), r1.id(), List.of(res1, res2), tpo.getEmail());

        // Step 5: Verify cannot publish Round 2 before Round 1 is published
        assertThatThrownBy(() -> driveRoundService.publishRoundResults(drive.getId(), r2.id(), tpo.getEmail()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("before Round 1 results are published");

        // Step 6: Publish Round 1 results
        DriveRoundResponse publishedR1 = driveRoundService.publishRoundResults(drive.getId(), r1.id(), tpo.getEmail());
        assertThat(publishedR1.resultsPublished()).isTrue();
        assertThat(publishedR1.publishedAt()).isNotNull();

        // Step 7: Verify Round 2 participants now ONLY contains the qualified student 1
        List<RoundParticipantResponse> r2Participants = driveRoundService.getParticipantsForRound(drive.getId(), r2.id());
        assertThat(r2Participants).hasSize(1);
        assertThat(r2Participants.get(0).studentId()).isEqualTo(student1.getId());
        assertThat(r2Participants.get(0).fullName()).isEqualTo("Aarav Sharma");

        // Step 8: Verify unsafe round edit is blocked once results are published
        UpdateRoundRequest updateReq = new UpdateRoundRequest("Modified Name", "ONLINE_TEST", "Updated");

        assertThatThrownBy(() -> driveRoundService.updateRound(drive.getId(), r1.id(), updateReq, tpo.getEmail()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Published result ke baad unsafe round edit blocked ho");
    }
}
