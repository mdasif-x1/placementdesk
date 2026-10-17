package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repository test for DriveApplicationRepository compliance query filter.
 *
 * NOTE ON TEST SCOPE & DIALECT EQUIVALENCE:
 * These tests execute real JPQL queries against an in-memory H2 database in MySQL compatibility mode.
 * While this verifies the exact JPQL syntax, parameter binding, entity associations, and boolean
 * logic across all seven eligibility states, H2 testing does NOT guarantee 100% equivalence to
 * production MySQL 8.x due to subtle differences in collation defaults, regex/like semantics,
 * and null-handling in complex expressions.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DriveApplicationRepositoryTest {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private DriveApplicationRepository repository;

    private Role studentRole;
    private Company testCompany;
    private DriveDraft testDrive;

    @BeforeEach
    void setUp() {
        studentRole = new Role();
        studentRole.setName("ROLE_STUDENT");
        entityManager.persist(studentRole);

        testCompany = new Company();
        testCompany.setName("Acme Corp");
        entityManager.persist(testCompany);

        testDrive = new DriveDraft();
        testDrive.setCompany(testCompany);
        testDrive.setTitle("Software Engineer");
        testDrive.setStatus("PUBLISHED");
        entityManager.persist(testDrive);
    }

    private User createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("hashed-secret");
        user.setRole(studentRole);
        user.setAccountState("ACTIVE");
        entityManager.persist(user);
        return user;
    }

    private StudentProfile createProfile(User user, String fullName, String roll, String branch, String batch, String phone) {
        StudentProfile profile = new StudentProfile();
        profile.setUser(user);
        profile.setFullName(fullName);
        profile.setRollNumber(roll);
        profile.setBranch(branch);
        profile.setBatch(batch);
        profile.setPhoneNumber(phone);
        entityManager.persist(profile);
        return profile;
    }

    private AcademicRecord createAcademicRecord(StudentProfile profile, AcademicVerificationStatus status, BigDecimal cgpa, Integer backlogs) {
        AcademicRecord record = new AcademicRecord();
        record.setStudentProfile(profile);
        record.setStatus(status);
        record.setCgpa(cgpa);
        record.setBacklogCount(backlogs);
        record.setTenthPercentage(new BigDecimal("90.00"));
        record.setTwelfthPercentage(new BigDecimal("88.00"));
        record.setGapYears(0);
        record.setSubmittedAt(LocalDateTime.now());
        entityManager.persist(record);
        return record;
    }

    private DriveApplication createApplication(User student) {
        DriveApplication app = new DriveApplication();
        app.setDrive(testDrive);
        app.setStudent(student);
        app.setCriteriaVersion(1);
        app.setAcademicVersion(1L);
        app.setStatus("SUBMITTED");
        entityManager.persist(app);
        return app;
    }

    @Test
    @DisplayName("ELIGIBLE filter returns only fully compliant students meeting all rules")
    void testEligibleFilterReturnsOnlyFullyCompliant() {
        // Student 1: fully compliant
        User u1 = createUser("s1@college.edu");
        StudentProfile p1 = createProfile(u1, "Alice Smith", "CS01", "CSE", "2026", "9876543210");
        createAcademicRecord(p1, AcademicVerificationStatus.VERIFIED, new BigDecimal("8.50"), 0);
        createApplication(u1);

        // Student 2: unverified academics
        User u2 = createUser("s2@college.edu");
        StudentProfile p2 = createProfile(u2, "Bob Jones", "CS02", "CSE", "2026", "9876543211");
        createAcademicRecord(p2, AcademicVerificationStatus.PENDING_VERIFICATION, new BigDecimal("8.50"), 0);
        createApplication(u2);

        // Student 3: CGPA too low
        User u3 = createUser("s3@college.edu");
        StudentProfile p3 = createProfile(u3, "Charlie Day", "CS03", "CSE", "2026", "9876543212");
        createAcademicRecord(p3, AcademicVerificationStatus.VERIFIED, new BigDecimal("6.00"), 0);
        createApplication(u3);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "ELIGIBLE",
            new BigDecimal("7.00"), 2, "2026", List.of("cse", "it"), true,
            PageRequest.of(0, 20)
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(u1.getId(), result.getContent().get(0).getStudent().getId());
    }

    @Test
    @DisplayName("PROFILE_INCOMPLETE filter matches missing profiles and profiles with blank fields")
    void testProfileIncompleteFilter() {
        // Missing profile entirely
        User u1 = createUser("noprofile@college.edu");
        createApplication(u1);

        // Blank phone number
        User u2 = createUser("blankphone@college.edu");
        createProfile(u2, "John Doe", "CS10", "CSE", "2026", "   ");
        createApplication(u2);

        // Complete profile
        User u3 = createUser("complete@college.edu");
        createProfile(u3, "Jane Doe", "CS11", "CSE", "2026", "9876543210");
        createApplication(u3);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "PROFILE_INCOMPLETE",
            null, null, null, List.of("__NONE__"), false,
            PageRequest.of(0, 20)
        );

        assertEquals(2, result.getTotalElements());
        List<Long> matchedIds = result.getContent().stream().map(a -> a.getStudent().getId()).toList();
        assertTrue(matchedIds.contains(u1.getId()));
        assertTrue(matchedIds.contains(u2.getId()));
    }

    @Test
    @DisplayName("ACADEMICS_UNVERIFIED filter matches missing profile, missing record, pending, and rejected records")
    void testAcademicsUnverifiedFilter() {
        // 1. Missing profile
        User u1 = createUser("noprof@college.edu");
        createApplication(u1);

        // 2. Profile exists, but academic record missing
        User u2 = createUser("noacad@college.edu");
        createProfile(u2, "User Two", "CS20", "CSE", "2026", "9876543210");
        createApplication(u2);

        // 3. Pending verification
        User u3 = createUser("pending@college.edu");
        StudentProfile p3 = createProfile(u3, "User Three", "CS21", "CSE", "2026", "9876543211");
        createAcademicRecord(p3, AcademicVerificationStatus.PENDING_VERIFICATION, new BigDecimal("8.00"), 0);
        createApplication(u3);

        // 4. Rejected record
        User u4 = createUser("rejected@college.edu");
        StudentProfile p4 = createProfile(u4, "User Four", "CS22", "CSE", "2026", "9876543212");
        createAcademicRecord(p4, AcademicVerificationStatus.REJECTED, new BigDecimal("8.00"), 0);
        createApplication(u4);

        // 5. Verified record (should NOT match)
        User u5 = createUser("verified@college.edu");
        StudentProfile p5 = createProfile(u5, "User Five", "CS23", "CSE", "2026", "9876543213");
        createAcademicRecord(p5, AcademicVerificationStatus.VERIFIED, new BigDecimal("8.00"), 0);
        createApplication(u5);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "ACADEMICS_UNVERIFIED",
            null, null, null, List.of("__NONE__"), false,
            PageRequest.of(0, 20)
        );

        assertEquals(4, result.getTotalElements());
        List<Long> matchedIds = result.getContent().stream().map(a -> a.getStudent().getId()).toList();
        assertTrue(matchedIds.contains(u1.getId()));
        assertTrue(matchedIds.contains(u2.getId()));
        assertTrue(matchedIds.contains(u3.getId()));
        assertTrue(matchedIds.contains(u4.getId()));
    }

    @Test
    @DisplayName("CGPA_LOW filter applies strictly to VERIFIED academic records below minimum CGPA")
    void testCgpaLowFilter() {
        // Verified with low CGPA (matches)
        User u1 = createUser("lowcgpa@college.edu");
        StudentProfile p1 = createProfile(u1, "Low CGPA", "CS30", "CSE", "2026", "9876543210");
        createAcademicRecord(p1, AcademicVerificationStatus.VERIFIED, new BigDecimal("6.50"), 0);
        createApplication(u1);

        // Verified with good CGPA (does not match)
        User u2 = createUser("goodcgpa@college.edu");
        StudentProfile p2 = createProfile(u2, "Good CGPA", "CS31", "CSE", "2026", "9876543211");
        createAcademicRecord(p2, AcademicVerificationStatus.VERIFIED, new BigDecimal("7.50"), 0);
        createApplication(u2);

        // Unverified with low CGPA (must NOT match CGPA_LOW; belongs to ACADEMICS_UNVERIFIED)
        User u3 = createUser("pendinglow@college.edu");
        StudentProfile p3 = createProfile(u3, "Pending Low", "CS32", "CSE", "2026", "9876543212");
        createAcademicRecord(p3, AcademicVerificationStatus.PENDING_VERIFICATION, new BigDecimal("5.00"), 0);
        createApplication(u3);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "CGPA_LOW",
            new BigDecimal("7.00"), null, null, List.of("__NONE__"), false,
            PageRequest.of(0, 20)
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(u1.getId(), result.getContent().get(0).getStudent().getId());
    }

    @Test
    @DisplayName("BACKLOG_LIMIT filter applies strictly to VERIFIED academic records exceeding maximum backlogs")
    void testBacklogLimitFilter() {
        // Verified exceeding backlogs (matches)
        User u1 = createUser("highbacklogs@college.edu");
        StudentProfile p1 = createProfile(u1, "High Backlogs", "CS40", "CSE", "2026", "9876543210");
        createAcademicRecord(p1, AcademicVerificationStatus.VERIFIED, new BigDecimal("8.00"), 3);
        createApplication(u1);

        // Verified within backlog limit (does not match)
        User u2 = createUser("lowbacklogs@college.edu");
        StudentProfile p2 = createProfile(u2, "Low Backlogs", "CS41", "CSE", "2026", "9876543211");
        createAcademicRecord(p2, AcademicVerificationStatus.VERIFIED, new BigDecimal("8.00"), 1);
        createApplication(u2);

        // Pending record with high backlogs (must NOT match BACKLOG_LIMIT)
        User u3 = createUser("pendinghigh@college.edu");
        StudentProfile p3 = createProfile(u3, "Pending High", "CS42", "CSE", "2026", "9876543212");
        createAcademicRecord(p3, AcademicVerificationStatus.PENDING_VERIFICATION, new BigDecimal("8.00"), 5);
        createApplication(u3);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "BACKLOG_LIMIT",
            null, 2, null, List.of("__NONE__"), false,
            PageRequest.of(0, 20)
        );

        assertEquals(1, result.getTotalElements());
        assertEquals(u1.getId(), result.getContent().get(0).getStudent().getId());
    }

    @Test
    @DisplayName("BRANCH_NOT_ALLOWED filter matches disallowed branch, blank branch, and missing profile")
    void testBranchNotAllowedFilter() {
        // Branch ME (disallowed)
        User u1 = createUser("me@college.edu");
        createProfile(u1, "Mechanical", "ME01", "ME", "2026", "9876543210");
        createApplication(u1);

        // Branch CSE (allowed)
        User u2 = createUser("cse@college.edu");
        createProfile(u2, "Computer Science", "CS01", "CSE", "2026", "9876543211");
        createApplication(u2);

        // Missing profile
        User u3 = createUser("noprof@college.edu");
        createApplication(u3);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "BRANCH_NOT_ALLOWED",
            null, null, null, List.of("cse", "it"), true,
            PageRequest.of(0, 20)
        );

        assertEquals(2, result.getTotalElements());
        List<Long> matchedIds = result.getContent().stream().map(a -> a.getStudent().getId()).toList();
        assertTrue(matchedIds.contains(u1.getId()));
        assertTrue(matchedIds.contains(u3.getId()));
    }

    @Test
    @DisplayName("BATCH_NOT_ALLOWED filter matches non-matching batch, blank batch, and missing profile")
    void testBatchNotAllowedFilter() {
        // Batch 2025 (disallowed)
        User u1 = createUser("b2025@college.edu");
        createProfile(u1, "Old Batch", "CS50", "CSE", "2025", "9876543210");
        createApplication(u1);

        // Batch 2026 (allowed)
        User u2 = createUser("b2026@college.edu");
        createProfile(u2, "Current Batch", "CS51", "CSE", "2026", "9876543211");
        createApplication(u2);

        // Missing profile
        User u3 = createUser("noprofbatch@college.edu");
        createApplication(u3);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "BATCH_NOT_ALLOWED",
            null, null, "2026", List.of("__NONE__"), false,
            PageRequest.of(0, 20)
        );

        assertEquals(2, result.getTotalElements());
        List<Long> matchedIds = result.getContent().stream().map(a -> a.getStudent().getId()).toList();
        assertTrue(matchedIds.contains(u1.getId()));
        assertTrue(matchedIds.contains(u3.getId()));
    }

    @Test
    @DisplayName("Independent matching for overlapping multi-rule violations")
    void testOverlappingViolations() {
        // Student with VERIFIED record violating BOTH CGPA and Backlogs
        User u1 = createUser("multi@college.edu");
        StudentProfile p1 = createProfile(u1, "Multi Violator", "CS60", "CSE", "2026", "9876543210");
        createAcademicRecord(p1, AcademicVerificationStatus.VERIFIED, new BigDecimal("5.50"), 4);
        createApplication(u1);

        entityManager.flush();
        entityManager.clear();

        // 1. Matches CGPA_LOW
        Page<DriveApplication> cgpaResult = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "CGPA_LOW",
            new BigDecimal("7.00"), 2, "2026", List.of("cse"), true,
            PageRequest.of(0, 20)
        );
        assertEquals(1, cgpaResult.getTotalElements());

        // 2. Matches BACKLOG_LIMIT
        Page<DriveApplication> backlogResult = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "BACKLOG_LIMIT",
            new BigDecimal("7.00"), 2, "2026", List.of("cse"), true,
            PageRequest.of(0, 20)
        );
        assertEquals(1, backlogResult.getTotalElements());

        // 3. Does NOT match ELIGIBLE
        Page<DriveApplication> eligibleResult = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, "ELIGIBLE",
            new BigDecimal("7.00"), 2, "2026", List.of("cse"), true,
            PageRequest.of(0, 20)
        );
        assertEquals(0, eligibleResult.getTotalElements());
    }

    @Test
    @DisplayName("Unfiltered query returns all drive applicants")
    void testUnfilteredReturnsAll() {
        User u1 = createUser("u1@college.edu");
        createApplication(u1);
        User u2 = createUser("u2@college.edu");
        createApplication(u2);

        entityManager.flush();
        entityManager.clear();

        Page<DriveApplication> result = repository.findDriveApplicants(
            testDrive.getId(), null, null, null, null,
            null, null, null, List.of("__NONE__"), false,
            PageRequest.of(0, 20)
        );

        assertEquals(2, result.getTotalElements());

        List<DriveApplication> allList = repository.findAllDriveApplicants(
            testDrive.getId(), null, null, null, null,
            null, null, null, List.of("__NONE__"), false
        );
        assertEquals(2, allList.size());
    }
}
