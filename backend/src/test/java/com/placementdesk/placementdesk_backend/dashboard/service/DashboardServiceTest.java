package com.placementdesk.placementdesk_backend.dashboard.service;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicRecordResponse;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicCorrectionRequestRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.dashboard.dto.StudentDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.dto.TpoDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewAllocationRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import com.placementdesk.placementdesk_backend.scheduling.repository.SchedulingReconciliationIssueRepository;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileChecklistItemResponse;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("T49: DashboardService Unit Tests")
class DashboardServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private StudentProfileService studentProfileService;
    @Mock
    private AcademicVerificationService academicVerificationService;
    @Mock
    private AcademicRecordRepository academicRecordRepository;
    @Mock
    private AcademicCorrectionRequestRepository academicCorrectionRequestRepository;
    @Mock
    private DriveDraftRepository driveDraftRepository;
    @Mock
    private InterviewAllocationRepository interviewAllocationRepository;
    @Mock
    private SchedulingReconciliationIssueRepository schedulingReconciliationIssueRepository;
    @Mock
    private PlacementOfferRepository placementOfferRepository;
    @Mock
    private InterviewSessionRepository interviewSessionRepository;

    @InjectMocks
    private DashboardService dashboardService;

    private User studentUser;

    @BeforeEach
    void setUp() {
        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        studentUser = new User();
        studentUser.setId(10L);
        studentUser.setEmail("student@kit.ac.in");
        studentUser.setRole(studentRole);
        studentUser.setAccountState("APPROVED");
    }

    @Test
    @DisplayName("getStudentDashboardSummary: Incomplete profile and not submitted academics")
    void getStudentDashboardSummary_IncompleteProfileAndUnsubmittedAcademics() {
        when(userRepository.findByEmail("student@kit.ac.in")).thenReturn(Optional.of(studentUser));

        ProfileResponse incompleteProfile = new ProfileResponse(
            1L, "Jane Doe", "21CS001", "CSE", "2025",
            "9999999999", Set.of("Java"), "https://github.com/jane", "https://linkedin.com/in/jane", "https://jane.dev",
            ProfileState.DRAFT, 40,
            List.of(
                new ProfileChecklistItemResponse("personal", "Personal details", true, true),
                new ProfileChecklistItemResponse("academic", "Academic details", false, true)
            ),
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
        );
        when(studentProfileService.getMyProfile("student@kit.ac.in")).thenReturn(incompleteProfile);
        when(academicVerificationService.getMyRecord("student@kit.ac.in")).thenReturn(Optional.empty());

        when(driveDraftRepository.countByStatusAndApplicationDeadlineAfter(eq("PUBLISHED"), any(LocalDateTime.class)))
            .thenReturn(3L);
        when(driveDraftRepository.countByStatusAndApplicationDeadlineBetween(eq("PUBLISHED"), any(LocalDateTime.class), any(LocalDateTime.class)))
            .thenReturn(1L);

        when(interviewAllocationRepository.countUpcomingSchedulesForStudent(eq(10L), any(LocalDateTime.class)))
            .thenReturn(0L);
        when(interviewAllocationRepository.findNextUpcomingSchedulesForStudent(eq(10L), any(LocalDateTime.class), any(Pageable.class)))
            .thenReturn(Collections.emptyList());

        when(placementOfferRepository.countByStudent_IdAndStatus(10L, "ISSUED")).thenReturn(0L);
        when(placementOfferRepository.countByStudent_IdAndStatus(10L, "ACCEPTED")).thenReturn(0L);
        when(placementOfferRepository.findByStudent_IdAndStatusOrderByExpiresAtAsc(10L, "ISSUED")).thenReturn(Collections.emptyList());

        StudentDashboardSummaryResponse summary = dashboardService.getStudentDashboardSummary("student@kit.ac.in");

        assertNotNull(summary);
        assertEquals(40, summary.profile().completenessPercentage());
        assertFalse(summary.profile().isComplete());
        assertEquals("Complete Academic details", summary.profile().nextAction());
        assertEquals("/profile", summary.profile().targetUrl());

        assertEquals("NOT_SUBMITTED", summary.academics().status());
        assertEquals("Not Submitted", summary.academics().statusLabel());
        assertEquals("/academics", summary.academics().targetUrl());

        assertEquals(3L, summary.activeDrives().eligibleCount());
        assertEquals(1L, summary.activeDrives().urgentDeadlineCount());
        assertEquals("/drives", summary.activeDrives().targetUrl());

        assertEquals(0L, summary.upcomingSchedule().count());
        assertNull(summary.upcomingSchedule().nextInterview());

        assertEquals(0L, summary.offers().pendingCount());
        assertEquals(0L, summary.offers().acceptedCount());
        assertFalse(summary.offers().hasExpiringSoon());
    }

    @Test
    @DisplayName("getStudentDashboardSummary: Verified academics, upcoming interview slot, and expiring offer")
    void getStudentDashboardSummary_WithUpcomingScheduleAndExpiringOffer() {
        when(userRepository.findByEmail("student@kit.ac.in")).thenReturn(Optional.of(studentUser));

        ProfileResponse completeProfile = new ProfileResponse(
            1L, "Jane Doe", "21CS001", "CSE", "2025",
            "9999999999", Set.of("Java"), "https://github.com/jane", "https://linkedin.com/in/jane", "https://jane.dev",
            ProfileState.SUBMITTED, 100,
            List.of(
                new ProfileChecklistItemResponse("personal", "Personal details", true, true),
                new ProfileChecklistItemResponse("academic", "Academic details", true, true)
            ),
            Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
        );
        when(studentProfileService.getMyProfile("student@kit.ac.in")).thenReturn(completeProfile);

        AcademicRecordResponse academicRecord = new AcademicRecordResponse(
            50L, BigDecimal.valueOf(90.0), BigDecimal.valueOf(90.0), null, BigDecimal.valueOf(8.5),
            0, 0, AcademicVerificationStatus.VERIFIED, 1L,
            LocalDateTime.now(), LocalDateTime.now(), null
        );
        when(academicVerificationService.getMyRecord("student@kit.ac.in")).thenReturn(Optional.of(academicRecord));
        when(academicCorrectionRequestRepository.existsByAcademicRecord_IdAndStatus(50L, AcademicCorrectionStatus.PENDING))
            .thenReturn(false);

        when(driveDraftRepository.countByStatusAndApplicationDeadlineAfter(eq("PUBLISHED"), any(LocalDateTime.class)))
            .thenReturn(5L);
        when(driveDraftRepository.countByStatusAndApplicationDeadlineBetween(eq("PUBLISHED"), any(LocalDateTime.class), any(LocalDateTime.class)))
            .thenReturn(0L);

        // Mock upcoming interview
        Company company = new Company();
        company.setName("Acme Tech");
        DriveDraft drive = new DriveDraft();
        drive.setCompany(company);
        DriveRound round = new DriveRound();
        round.setName("Technical Interview");
        InterviewRoom room = new InterviewRoom();
        room.setName("Lab 3");
        InterviewPanel panel = new InterviewPanel();
        panel.setName("Panel Alpha");

        InterviewAllocation alloc = new InterviewAllocation();
        alloc.setId(100L);
        alloc.setDrive(drive);
        alloc.setRound(round);
        alloc.setRoom(room);
        alloc.setPanel(panel);
        alloc.setStartTime(LocalDateTime.now().plusHours(3));
        alloc.setEndTime(LocalDateTime.now().plusHours(4));

        when(interviewAllocationRepository.countUpcomingSchedulesForStudent(eq(10L), any(LocalDateTime.class)))
            .thenReturn(1L);
        when(interviewAllocationRepository.findNextUpcomingSchedulesForStudent(eq(10L), any(LocalDateTime.class), any(Pageable.class)))
            .thenReturn(List.of(alloc));

        // Mock active offer expiring in 12 hours
        PlacementOffer offer = new PlacementOffer();
        offer.setId(200L);
        offer.setStatus("ISSUED");
        offer.setExpiresAt(LocalDateTime.now().plusHours(12));

        when(placementOfferRepository.countByStudent_IdAndStatus(10L, "ISSUED")).thenReturn(1L);
        when(placementOfferRepository.countByStudent_IdAndStatus(10L, "ACCEPTED")).thenReturn(0L);
        when(placementOfferRepository.findByStudent_IdAndStatusOrderByExpiresAtAsc(10L, "ISSUED"))
            .thenReturn(List.of(offer));

        StudentDashboardSummaryResponse summary = dashboardService.getStudentDashboardSummary("student@kit.ac.in");

        assertTrue(summary.profile().isComplete());
        assertEquals(100, summary.profile().completenessPercentage());
        assertEquals("Profile ready for campus placements", summary.profile().nextAction());

        assertEquals("VERIFIED", summary.academics().status());
        assertEquals("Verified by Placement Office", summary.academics().statusLabel());
        assertEquals("/academics", summary.academics().targetUrl());

        assertEquals(1L, summary.upcomingSchedule().count());
        assertNotNull(summary.upcomingSchedule().nextInterview());
        assertEquals("Acme Tech", summary.upcomingSchedule().nextInterview().companyName());
        assertEquals("Technical Interview", summary.upcomingSchedule().nextInterview().roundName());
        assertEquals("Lab 3", summary.upcomingSchedule().nextInterview().roomName());
        assertEquals("Panel Alpha", summary.upcomingSchedule().nextInterview().panelName());

        assertEquals(1L, summary.offers().pendingCount());
        assertTrue(summary.offers().hasExpiringSoon());
    }

    @Test
    @DisplayName("getTpoDashboardSummary: Aggregates real queues and formats human labels")
    void getTpoDashboardSummary_AggregatesQueuesAndFormatsHumanLabels() {
        when(userRepository.countByRole_NameAndAccountState("STUDENT", "PENDING_APPROVAL")).thenReturn(12L);
        when(academicRecordRepository.countByStatus(AcademicVerificationStatus.PENDING_VERIFICATION)).thenReturn(8L);
        when(academicCorrectionRequestRepository.countByStatus(AcademicCorrectionStatus.PENDING)).thenReturn(2L);
        when(driveDraftRepository.countByStatus("PUBLISHED")).thenReturn(4L);
        when(driveDraftRepository.countByStatus("DRAFT")).thenReturn(2L);
        when(driveDraftRepository.countByStatus("COMPLETED")).thenReturn(1L);
        when(schedulingReconciliationIssueRepository.countByStatus("OPEN")).thenReturn(3L);
        when(placementOfferRepository.countByStatus("ISSUED")).thenReturn(5L);
        when(placementOfferRepository.countByStatus("ACCEPTED")).thenReturn(15L);
        when(placementOfferRepository.countByStatus("WITHDRAWN")).thenReturn(1L);
        when(interviewSessionRepository.countByStateIn(anyCollection())).thenReturn(6L);
        when(interviewSessionRepository.countByState("COMPLETED")).thenReturn(20L);

        TpoDashboardSummaryResponse response = dashboardService.getTpoDashboardSummary();

        assertNotNull(response);

        // 1. Account approvals
        assertEquals(12L, response.accountApprovals().pendingCount());
        assertEquals("Review 12 pending student accounts", response.accountApprovals().actionLabel());
        assertEquals("/admin/students?state=pending", response.accountApprovals().targetUrl());

        // 2. Academic reviews
        assertEquals(8L, response.academicReviews().pendingVerificationCount());
        assertEquals(2L, response.academicReviews().pendingCorrectionCount());
        assertEquals(10L, response.academicReviews().totalPendingCount());
        assertEquals("Review 10 pending academic submissions", response.academicReviews().actionLabel());
        assertEquals("/admin/academics?status=SUBMITTED", response.academicReviews().targetUrl());

        // 3. Drives
        assertEquals(4L, response.drives().activePublishedCount());
        assertEquals(2L, response.drives().draftsCount());
        assertEquals(1L, response.drives().completedCount());
        assertEquals("2 draft drives awaiting publication", response.drives().actionLabel());
        assertEquals("/tpo/drive-drafts", response.drives().targetUrl());

        // 4. Reliability queue
        assertEquals(3L, response.reliability().openIssuesCount());
        assertTrue(response.reliability().hasActionRequired());
        assertEquals("Resolve 3 operational scheduling issues", response.reliability().actionLabel());
        assertEquals("/tpo/failed-work?status=OPEN", response.reliability().targetUrl());

        // 5. Offers
        assertEquals(5L, response.offers().pendingDecisionCount());
        assertEquals(15L, response.offers().acceptedCount());
        assertEquals(1L, response.offers().withdrawnCount());
        assertEquals("5 active offers awaiting candidate decision", response.offers().actionLabel());
        assertEquals("/tpo/offers?status=ISSUED", response.offers().targetUrl());

        // 6. Operations
        assertEquals(6L, response.operations().activeSessionsCount());
        assertEquals(20L, response.operations().completedSessionsCount());
        assertEquals("6 interview sessions active today", response.operations().actionLabel());
        assertEquals("/tpo/placement-day", response.operations().targetUrl());
    }

    @Test
    @DisplayName("getTpoDashboardSummary: Clean empty state when all queues are 0")
    void getTpoDashboardSummary_EmptyState() {
        when(userRepository.countByRole_NameAndAccountState("STUDENT", "PENDING_APPROVAL")).thenReturn(0L);
        when(academicRecordRepository.countByStatus(AcademicVerificationStatus.PENDING_VERIFICATION)).thenReturn(0L);
        when(academicCorrectionRequestRepository.countByStatus(AcademicCorrectionStatus.PENDING)).thenReturn(0L);
        when(driveDraftRepository.countByStatus("PUBLISHED")).thenReturn(0L);
        when(driveDraftRepository.countByStatus("DRAFT")).thenReturn(0L);
        when(driveDraftRepository.countByStatus("COMPLETED")).thenReturn(0L);
        when(schedulingReconciliationIssueRepository.countByStatus("OPEN")).thenReturn(0L);
        when(placementOfferRepository.countByStatus("ISSUED")).thenReturn(0L);
        when(placementOfferRepository.countByStatus("ACCEPTED")).thenReturn(0L);
        when(placementOfferRepository.countByStatus("WITHDRAWN")).thenReturn(0L);
        when(interviewSessionRepository.countByStateIn(anyCollection())).thenReturn(0L);
        when(interviewSessionRepository.countByState("COMPLETED")).thenReturn(0L);

        TpoDashboardSummaryResponse response = dashboardService.getTpoDashboardSummary();

        assertNotNull(response);
        assertEquals(0L, response.accountApprovals().pendingCount());
        assertEquals("All student registrations reviewed", response.accountApprovals().actionLabel());

        assertEquals(0L, response.academicReviews().totalPendingCount());
        assertEquals("Academic verification queue clear", response.academicReviews().actionLabel());

        assertEquals(0L, response.reliability().openIssuesCount());
        assertFalse(response.reliability().hasActionRequired());
        assertEquals("Zero operational scheduling issues", response.reliability().actionLabel());

        assertEquals(0L, response.offers().pendingDecisionCount());
        assertEquals("All candidate offers decided", response.offers().actionLabel());

        assertEquals(0L, response.operations().activeSessionsCount());
        assertEquals("No active placement-day interviews", response.operations().actionLabel());
    }
}
