package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.notification.dto.AnnouncementResponse;
import com.placementdesk.placementdesk_backend.notification.dto.CreateAnnouncementRequest;
import com.placementdesk.placementdesk_backend.notification.dto.NotificationResponse;
import com.placementdesk.placementdesk_backend.notification.entity.Announcement;
import com.placementdesk.placementdesk_backend.notification.entity.InAppNotification;
import com.placementdesk.placementdesk_backend.notification.repository.AnnouncementRepository;
import com.placementdesk.placementdesk_backend.notification.repository.InAppNotificationRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationAndAnnouncementServiceTest {

    @Autowired
    private NotificationAndAnnouncementService service;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private InAppNotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StudentProfileRepository profileRepository;

    @Autowired
    private DriveDraftRepository driveRepository;

    @Autowired
    private DriveApplicationRepository applicationRepository;

    @Autowired
    private com.placementdesk.placementdesk_backend.notification.repository.JobQueueRepository jobQueueRepository;

    @Autowired
    private EntityManager entityManager;

    private User tpoUser;
    private User csStudent;
    private User ecStudent;
    private Role studentRole;
    private Role tpoRole;

    @BeforeEach
    void setUp() {
        tpoRole = new Role();
        tpoRole.setName("ROLE_TPO");
        entityManager.persist(tpoRole);

        studentRole = new Role();
        studentRole.setName("ROLE_STUDENT");
        entityManager.persist(studentRole);

        tpoUser = new User();
        tpoUser.setEmail("tpo@college.edu");
        tpoUser.setPasswordHash("hashed");
        tpoUser.setAccountState("APPROVED");
        tpoUser.setRole(tpoRole);
        entityManager.persist(tpoUser);

        csStudent = new User();
        csStudent.setEmail("cs_student@college.edu");
        csStudent.setPasswordHash("hashed");
        csStudent.setAccountState("APPROVED");
        csStudent.setRole(studentRole);
        entityManager.persist(csStudent);

        StudentProfile csProfile = new StudentProfile();
        csProfile.setUser(csStudent);
        csProfile.setFullName("CS Student");
        csProfile.setRollNumber("CS001");
        csProfile.setBranch("CSE");
        csProfile.setBatch("2026");
        entityManager.persist(csProfile);

        ecStudent = new User();
        ecStudent.setEmail("ec_student@college.edu");
        ecStudent.setPasswordHash("hashed");
        ecStudent.setAccountState("APPROVED");
        ecStudent.setRole(studentRole);
        entityManager.persist(ecStudent);

        StudentProfile ecProfile = new StudentProfile();
        ecProfile.setUser(ecStudent);
        ecProfile.setFullName("EC Student");
        ecProfile.setRollNumber("EC001");
        ecProfile.setBranch("ECE");
        ecProfile.setBatch("2025");
        entityManager.persist(ecProfile);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Announcement with BRANCH audience should only create notification for matching branch students")
    void branchAudienceShouldOnlyTargetMatchingStudents() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "CSE Workshop",
            "Workshop on Systems Programming",
            "BRANCH",
            "CSE",
            null,
            null,
            false
        );

        AnnouncementResponse created = service.createAnnouncement(request, tpoUser.getId());
        assertNotNull(created.id());

        // csStudent should have received in-app notification
        Page<NotificationResponse> csNotifs = service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10));
        assertEquals(1, csNotifs.getTotalElements());
        assertEquals("CSE Workshop", csNotifs.getContent().get(0).title());

        // ecStudent should NOT have received notification
        Page<NotificationResponse> ecNotifs = service.getStudentNotifications(ecStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, ecNotifs.getTotalElements());

        // csStudent can see announcement in feed
        Page<AnnouncementResponse> csAnnouncements = service.getAnnouncementsForStudent(csStudent.getId(), PageRequest.of(0, 10));
        assertEquals(1, csAnnouncements.getTotalElements());

        // ecStudent cannot see announcement in feed
        Page<AnnouncementResponse> ecAnnouncements = service.getAnnouncementsForStudent(ecStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, ecAnnouncements.getTotalElements());
    }

    @Test
    @DisplayName("Announcement with ALL audience should create notification for all students")
    void allAudienceShouldTargetAllStudents() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Campus Holiday",
            "Campus is closed tomorrow",
            "ALL",
            null,
            null,
            null,
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        assertEquals(1, service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10)).getTotalElements());
        assertEquals(1, service.getStudentNotifications(ecStudent.getId(), PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    @DisplayName("Announcement should target students whose role name is STUDENT without ROLE_ prefix")
    void allAudienceShouldTargetStudentsWithUnprefixedRoleName() {
        Role unprefixedRole = new Role();
        unprefixedRole.setName("STUDENT");
        entityManager.persist(unprefixedRole);

        User testStudent = new User();
        testStudent.setEmail("unprefixed_student@college.edu");
        testStudent.setPasswordHash("hashed");
        testStudent.setAccountState("APPROVED");
        testStudent.setRole(unprefixedRole);
        entityManager.persist(testStudent);

        entityManager.flush();

        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Notice",
            "General Notice",
            "ALL",
            null,
            null,
            null,
            null
        );

        service.createAnnouncement(request, tpoUser.getId());

        assertEquals(1, service.getStudentNotifications(testStudent.getId(), PageRequest.of(0, 10)).getTotalElements());
    }

    @Test
    @DisplayName("Notification read and acknowledged states must remain distinct and track timestamps")
    void readAndAcknowledgedStatesShouldBeDistinct() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Urgent Action",
            "Please confirm attendance",
            "ALL",
            null,
            null,
            null,
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        Page<NotificationResponse> notifs = service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10));
        Long notifId = notifs.getContent().get(0).id();

        assertEquals("DELIVERED", notifs.getContent().get(0).status());
        assertNull(notifs.getContent().get(0).readAt());
        assertNull(notifs.getContent().get(0).acknowledgedAt());
        assertEquals(1, service.getUnreadNotificationCount(csStudent.getId()));

        // Mark as READ
        service.markNotificationAsRead(notifId, csStudent.getId());

        InAppNotification readNotif = notificationRepository.findById(notifId).orElseThrow();
        assertEquals("READ", readNotif.getStatus());
        assertNotNull(readNotif.getReadAt());
        assertNull(readNotif.getAcknowledgedAt());
        assertEquals(0, service.getUnreadNotificationCount(csStudent.getId())); // unread count decreases

        // Mark as ACKNOWLEDGED
        service.markNotificationAsAcknowledged(notifId, csStudent.getId());

        InAppNotification ackNotif = notificationRepository.findById(notifId).orElseThrow();
        assertEquals("ACKNOWLEDGED", ackNotif.getStatus());
        assertNotNull(ackNotif.getReadAt());
        assertNotNull(ackNotif.getAcknowledgedAt());
    }

    @Test
    @DisplayName("A student cannot read or acknowledge another student's notification")
    void studentCannotModifyAnotherStudentsNotification() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Private Note",
            "Details here",
            "BRANCH",
            "CSE",
            null,
            null,
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        Page<NotificationResponse> csNotifs = service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10));
        Long csNotifId = csNotifs.getContent().get(0).id();

        // ecStudent tries to acknowledge csStudent's notification
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.markNotificationAsAcknowledged(csNotifId, ecStudent.getId()));
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () -> service.markNotificationAsRead(csNotifId, ecStudent.getId()));

        // Regression assertion: Prove that csStudent's notification remains completely unchanged
        InAppNotification unchangedNotif = notificationRepository.findById(csNotifId).orElseThrow();
        assertEquals("DELIVERED", unchangedNotif.getStatus());
        assertNull(unchangedNotif.getReadAt());
        assertNull(unchangedNotif.getAcknowledgedAt());
    }

    @Test
    @DisplayName("Announcement with BATCH audience should only create notification for matching batch students")
    void batchAudienceShouldOnlyTargetMatchingStudents() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Batch 2026 Briefing",
            "Placement policy for 2026 batch",
            "BATCH",
            null,
            "2026",
            null,
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        // csStudent (batch 2026) receives notification
        Page<NotificationResponse> csNotifs = service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10));
        assertEquals(1, csNotifs.getTotalElements());

        // ecStudent (batch 2025) does NOT receive notification
        Page<NotificationResponse> ecNotifs = service.getStudentNotifications(ecStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, ecNotifs.getTotalElements());
    }

    @Test
    @DisplayName("Announcement with DRIVE audience should target active applicants and exclude withdrawn and non-applicant students")
    void driveAudienceShouldTargetActiveApplicantsAndExcludeWithdrawnAndNonApplicants() {
        com.placementdesk.placementdesk_backend.companyDrive.entity.Company company =
            new com.placementdesk.placementdesk_backend.companyDrive.entity.Company();
        company.setName("Acme Tech");
        entityManager.persist(company);

        DriveDraft drive = new DriveDraft();
        drive.setCompany(company);
        drive.setTitle("Backend Engineer");
        drive.setStatus("PUBLISHED");
        entityManager.persist(drive);

        // csStudent is an active applicant (SUBMITTED)
        DriveApplication activeApp = new DriveApplication();
        activeApp.setDrive(drive);
        activeApp.setStudent(csStudent);
        activeApp.setCriteriaVersion(1);
        activeApp.setAcademicVersion(1L);
        activeApp.setStatus("SUBMITTED");
        entityManager.persist(activeApp);

        // Create withdrawn student with WITHDRAWN status
        User withdrawnStudent = new User();
        withdrawnStudent.setEmail("withdrawn_student@college.edu");
        withdrawnStudent.setPasswordHash("hashed");
        withdrawnStudent.setAccountState("APPROVED");
        withdrawnStudent.setRole(studentRole);
        entityManager.persist(withdrawnStudent);

        StudentProfile withdrawnProfile = new StudentProfile();
        withdrawnProfile.setUser(withdrawnStudent);
        withdrawnProfile.setFullName("Withdrawn Student");
        withdrawnProfile.setRollNumber("W001");
        withdrawnProfile.setBranch("CSE");
        withdrawnProfile.setBatch("2026");
        entityManager.persist(withdrawnProfile);

        DriveApplication withdrawnApp = new DriveApplication();
        withdrawnApp.setDrive(drive);
        withdrawnApp.setStudent(withdrawnStudent);
        withdrawnApp.setCriteriaVersion(1);
        withdrawnApp.setAcademicVersion(1L);
        withdrawnApp.setStatus("WITHDRAWN");
        withdrawnApp.setWithdrawnAt(java.time.LocalDateTime.now());
        entityManager.persist(withdrawnApp);

        entityManager.flush();
        entityManager.clear();

        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Interview Venue Changed",
            "Report to Lab 3",
            "DRIVE",
            null,
            null,
            drive.getId(),
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        // 1. Active applicant (csStudent) receives in-app notification & sees in feed
        Page<NotificationResponse> csNotifs = service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10));
        assertEquals(1, csNotifs.getTotalElements());
        Page<AnnouncementResponse> csAnnouncements = service.getAnnouncementsForStudent(csStudent.getId(), PageRequest.of(0, 10));
        assertEquals(1, csAnnouncements.getTotalElements());

        // 2. Non-applicant (ecStudent) does NOT receive notification & cannot see in feed
        Page<NotificationResponse> ecNotifs = service.getStudentNotifications(ecStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, ecNotifs.getTotalElements());
        Page<AnnouncementResponse> ecAnnouncements = service.getAnnouncementsForStudent(ecStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, ecAnnouncements.getTotalElements());

        // 3. Withdrawn applicant (withdrawnStudent) does NOT receive notification & cannot see in feed
        Page<NotificationResponse> withdrawnNotifs = service.getStudentNotifications(withdrawnStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, withdrawnNotifs.getTotalElements());
        Page<AnnouncementResponse> withdrawnAnnouncements = service.getAnnouncementsForStudent(withdrawnStudent.getId(), PageRequest.of(0, 10));
        assertEquals(0, withdrawnAnnouncements.getTotalElements());
    }

    @Test
    @DisplayName("Companion email job should be enqueued when enabled and omitted when disabled")
    void companionEmailJobShouldBeEnqueuedWhenEnabledAndOmittedWhenDisabled() {
        CreateAnnouncementRequest enabledRequest = new CreateAnnouncementRequest(
            "Registration Open",
            "Please register today",
            "BRANCH",
            "CSE",
            null,
            null,
            true // sendCompanionEmail enabled
        );

        int initialSyncs = org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().size();
        service.createAnnouncement(enabledRequest, tpoUser.getId());

        // Trigger only new afterCommit synchronizations
        java.util.List<org.springframework.transaction.support.TransactionSynchronization> syncs =
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations();
        for (int i = initialSyncs; i < syncs.size(); i++) {
            syncs.get(i).afterCommit();
        }

        List<com.placementdesk.placementdesk_backend.notification.entity.JobQueue> jobs = jobQueueRepository.findAll();
        assertFalse(jobs.isEmpty());
        assertTrue(jobs.stream().anyMatch(j -> "EMAIL".equals(j.getJobType()) && j.getPayload().contains("cs_student@college.edu")));

        long emailJobCountBefore = jobs.size();

        int syncsBeforeDisabled = org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations().size();
        CreateAnnouncementRequest disabledRequest = new CreateAnnouncementRequest(
            "Notice",
            "No email companion",
            "BRANCH",
            "CSE",
            null,
            null,
            false // sendCompanionEmail disabled
        );

        service.createAnnouncement(disabledRequest, tpoUser.getId());

        java.util.List<org.springframework.transaction.support.TransactionSynchronization> newSyncs =
            org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations();
        for (int i = syncsBeforeDisabled; i < newSyncs.size(); i++) {
            newSyncs.get(i).afterCommit();
        }

        assertEquals(emailJobCountBefore, jobQueueRepository.findAll().size());
    }

    @Test
    @DisplayName("Fetching student notifications should transition ACCEPTED status to DELIVERED")
    void getStudentNotificationsShouldTransitionAcceptedToDelivered() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Urgent Update",
            "Check guidelines",
            "ALL",
            null,
            null,
            null,
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        // Before fetch, DB entity is in ACCEPTED status
        List<InAppNotification> initialNotifs = notificationRepository.findAll();
        assertFalse(initialNotifs.isEmpty());
        assertEquals("ACCEPTED", initialNotifs.get(0).getStatus());

        // Fetch student notifications
        Page<NotificationResponse> fetched = service.getStudentNotifications(csStudent.getId(), PageRequest.of(0, 10));
        assertEquals(1, fetched.getTotalElements());
        assertEquals("DELIVERED", fetched.getContent().get(0).status());

        // Verify entity in DB was updated to DELIVERED
        InAppNotification updated = notificationRepository.findById(fetched.getContent().get(0).id()).orElseThrow();
        assertEquals("DELIVERED", updated.getStatus());
    }

    @Test
    @DisplayName("TPO announcements should return paginated historical broadcasts")
    void tpoAnnouncementsShouldReturnPaginatedList() {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "TPO Broadcast",
            "Broadcast body",
            "ALL",
            null,
            null,
            null,
            false
        );

        service.createAnnouncement(request, tpoUser.getId());

        Page<AnnouncementResponse> page = service.getTpoAnnouncements(PageRequest.of(0, 10));
        assertEquals(1, page.getTotalElements());
        assertEquals("TPO Broadcast", page.getContent().get(0).title());
    }
}
