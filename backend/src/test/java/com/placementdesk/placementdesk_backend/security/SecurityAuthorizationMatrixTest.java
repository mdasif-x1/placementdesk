package com.placementdesk.placementdesk_backend.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.academicVerification.service.AcademicVerificationService;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveApplicationService;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveLifecycleService;
import com.placementdesk.placementdesk_backend.dashboard.dto.StudentDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.dto.TpoDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.service.DashboardService;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponseRequest;
import com.placementdesk.placementdesk_backend.offer.service.OfferService;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationHistoryResponse;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import com.placementdesk.placementdesk_backend.scheduling.service.CalendarIcsService;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService;
import com.placementdesk.placementdesk_backend.studentProfile.dto.ProfileResponse;
import com.placementdesk.placementdesk_backend.studentProfile.service.StudentProfileService;
import com.placementdesk.placementdesk_backend.studentResume.dto.ResumeDownloadResponse;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import com.placementdesk.placementdesk_backend.studentResume.storage.SupabaseStorageClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * T53: Comprehensive Security Review & Authorization Boundary Test Suite.
 *
 * Verifies:
 * 1. Cross-Student Insecure Direct Object Reference (IDOR) prevention.
 * 2. Strict Role Boundaries (Student cannot execute TPO mutations; TPO cannot perform Student actions).
 * 3. Anonymous Access Rejection on all protected operational endpoints.
 * 4. CSRF Protection (missing/invalid token rejects mutations; valid token allows; safe GET allowed).
 * 5. Private File Download protection (Resumes signed URLs, iCalendar feeds, CSV exports).
 */
@SpringBootTest
@ActiveProfiles("test")
@DisplayName("T53: Security Review & Authorization Boundary Verification")
class SecurityAuthorizationMatrixTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private StudentProfileService studentProfileService;

    @MockitoBean
    private StudentResumeService studentResumeService;

    @MockitoBean
    private SupabaseStorageClient supabaseStorageClient;

    @MockitoBean
    private DriveApplicationService driveApplicationService;

    @MockitoBean
    private SchedulingAllocationService schedulingAllocationService;

    @MockitoBean
    private CalendarIcsService calendarIcsService;

    @MockitoBean
    private OfferService offerService;

    @MockitoBean
    private DashboardService dashboardService;

    @MockitoBean
    private DriveLifecycleService driveLifecycleService;

    @MockitoBean
    private AcademicVerificationService academicVerificationService;

    private MockMvc mockMvc;

    private User student1;
    private User student2;
    private User tpoUser;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Role studentRole = new Role();
        studentRole.setName("ROLE_STUDENT");

        Role tpoRole = new Role();
        tpoRole.setName("ROLE_TPO");

        student1 = new User();
        student1.setId(101L);
        student1.setEmail("student1@college.edu");
        student1.setRole(studentRole);

        student2 = new User();
        student2.setId(102L);
        student2.setEmail("student2@college.edu");
        student2.setRole(studentRole);

        tpoUser = new User();
        tpoUser.setId(1L);
        tpoUser.setEmail("tpo@college.edu");
        tpoUser.setRole(tpoRole);

        when(userRepository.findByEmail("student1@college.edu")).thenReturn(Optional.of(student1));
        when(userRepository.findByEmail("student2@college.edu")).thenReturn(Optional.of(student2));
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpoUser));
    }

    // =========================================================================
    // 1. Cross-Student IDOR Prevention
    // =========================================================================
    @Nested
    @DisplayName("1. IDOR Protection (Cross-Student Access Prevention)")
    class IdorProtectionTests {

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to access another student's profile via admin endpoint -> 403 Forbidden")
        void studentCannotAccessOtherStudentProfileViaAdmin() throws Exception {
            mockMvc.perform(get("/api/admin/students/102/profile"))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 accessing their own profile -> 200 OK")
        void studentAccessesOwnProfile_Success() throws Exception {
            ProfileResponse mockProfile = new ProfileResponse(
                101L, "Student One", "CS2026-001", "CSE", "2026", "9876543210",
                Collections.emptySet(), null, null, null,
                com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState.DRAFT,
                50, Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
            );

            when(studentProfileService.getMyProfile("student1@college.edu")).thenReturn(mockProfile);

            mockMvc.perform(get("/api/student/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rollNumber").value("CS2026-001"));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to download Student 2's resume version -> 400 Bad Request (Resource not found for student)")
        void studentCannotDownloadOtherStudentResume() throws Exception {
            when(studentResumeService.createMyResumeDownloadUrl("student1@college.edu", 202L))
                .thenThrow(new IllegalArgumentException("Resume version not found for this student"));

            mockMvc.perform(get("/api/student/resumes/202/download"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Resume version not found for this student"));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 downloading own verified resume version -> 200 OK with signed URL")
        void studentDownloadsOwnResume_Success() throws Exception {
            when(studentResumeService.createMyResumeDownloadUrl("student1@college.edu", 101L))
                .thenReturn("https://storage.college.edu/resumes/signed-download-101.pdf?token=xyz");

            mockMvc.perform(get("/api/student/resumes/101/download"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.downloadUrl").value("https://storage.college.edu/resumes/signed-download-101.pdf?token=xyz"));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to view Student 2's application timeline -> 400 Bad Request (Application not found)")
        void studentCannotViewOtherStudentApplicationTimeline() throws Exception {
            when(driveApplicationService.getStudentApplicationTimeline(2002L, "student1@college.edu"))
                .thenThrow(new IllegalArgumentException("Application not found"));

            mockMvc.perform(get("/api/student/applications/2002/timeline"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Application not found"));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to withdraw Student 2's application -> 400 Bad Request")
        void studentCannotWithdrawOtherStudentApplication() throws Exception {
            when(driveApplicationService.withdraw(eq(2002L), eq("student1@college.edu"), any()))
                .thenThrow(new IllegalArgumentException("Application not found"));

            mockMvc.perform(post("/api/student/applications/2002/withdraw")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"reason\":\"Withdrawing\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Application not found"));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 viewing own application timeline -> 200 OK")
        void studentViewsOwnApplicationTimeline_Success() throws Exception {
            DriveApplicationTimelineResponse response = new DriveApplicationTimelineResponse(
                1001L, 50L, "Acme Corp", "Software Engineer Drive", "SUBMITTED",
                LocalDateTime.now(), null, null, 1, 1L, 101L, List.of()
            );

            when(driveApplicationService.getStudentApplicationTimeline(1001L, "student1@college.edu"))
                .thenReturn(response);

            mockMvc.perform(get("/api/student/applications/1001/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(1001L))
                .andExpect(jsonPath("$.companyName").value("Acme Corp"));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to view Student 2's interview schedule history -> 403 Forbidden")
        void studentCannotViewOtherStudentScheduleHistory() throws Exception {
            when(schedulingAllocationService.getAllocationHistoryForStudent(5002L, "student1@college.edu"))
                .thenThrow(new AccessDeniedException("You are not authorized to view another student's schedule history"));

            mockMvc.perform(get("/api/student/schedules/5002/history"))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to download Student 2's calendar (.ics) -> 403 Forbidden")
        void studentCannotDownloadOtherStudentCalendarIcs() throws Exception {
            when(schedulingAllocationService.getPublishedAllocationForStudent(5002L, "student1@college.edu"))
                .thenThrow(new AccessDeniedException("Unauthorized to access this interview allocation"));

            mockMvc.perform(get("/api/student/schedules/5002/calendar.ics"))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to view Student 2's placement offer -> 403 Forbidden")
        void studentCannotViewOtherStudentOffer() throws Exception {
            when(offerService.getOfferByIdForStudent(9002L, 101L))
                .thenThrow(new AccessDeniedException("Access denied: You can only view your own placement offers"));

            mockMvc.perform(get("/api/student/offers/9002"))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student 1 attempting to respond to Student 2's placement offer -> 403 Forbidden")
        void studentCannotRespondToOtherStudentOffer() throws Exception {
            OfferResponseRequest req = new OfferResponseRequest("ACCEPT", 1, "Accepting");

            when(offerService.respondToOffer(eq(9002L), any(), eq(101L)))
                .thenThrow(new AccessDeniedException("Access denied: You can only respond to your own placement offers"));

            mockMvc.perform(post("/api/student/offers/9002/respond")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // 2. Role Boundary Enforcement
    // =========================================================================
    @Nested
    @DisplayName("2. Role Boundary Enforcement (Student vs TPO Action Separation)")
    class RoleBoundaryTests {

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student attempting TPO company creation -> 403 Forbidden")
        void studentCannotCreateCompany() throws Exception {
            mockMvc.perform(post("/api/tpo/companies")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"Sneaky Company\"}"))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student attempting TPO drive publishing -> 403 Forbidden")
        void studentCannotPublishDrive() throws Exception {
            mockMvc.perform(post("/api/tpo/drives/100/publish")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student attempting TPO offer issuance -> 403 Forbidden")
        void studentCannotIssueOffer() throws Exception {
            mockMvc.perform(post("/api/tpo/offers")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"driveId\":1,\"studentId\":102}"))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student attempting TPO academic approval -> 403 Forbidden")
        void studentCannotApproveAcademics() throws Exception {
            mockMvc.perform(post("/api/admin/academics/5/approve")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Student attempting TPO student account activation/approval -> 403 Forbidden")
        void studentCannotApproveStudentAccount() throws Exception {
            mockMvc.perform(post("/api/admin/students/102/approve")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
        @DisplayName("TPO attempting student profile submission -> 403 Forbidden")
        void tpoCannotSubmitStudentProfile() throws Exception {
            mockMvc.perform(post("/api/student/profile/submit")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
        @DisplayName("TPO attempting student offer response -> 403 Forbidden")
        void tpoCannotRespondToStudentOffer() throws Exception {
            mockMvc.perform(post("/api/student/offers/10/respond")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"responseType\":\"ACCEPT\"}"))
                .andExpect(status().isForbidden());
        }
    }

    // =========================================================================
    // 3. Anonymous Access Rejection
    // =========================================================================
    @Nested
    @DisplayName("3. Anonymous Access Control")
    class AnonymousAccessTests {

        @Test
        @DisplayName("Anonymous user accessing student dashboard summary -> 403 Forbidden")
        void anonymousStudentDashboard_Forbidden() throws Exception {
            mockMvc.perform(get("/api/student/dashboard/summary"))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Anonymous user accessing TPO dashboard summary -> 403 Forbidden")
        void anonymousTpoDashboard_Forbidden() throws Exception {
            mockMvc.perform(get("/api/tpo/dashboard/summary"))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Anonymous user accessing student profile -> 403 Forbidden")
        void anonymousStudentProfile_Forbidden() throws Exception {
            mockMvc.perform(get("/api/student/profile"))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Anonymous user accessing TPO company list -> 403 Forbidden")
        void anonymousTpoCompanies_Forbidden() throws Exception {
            mockMvc.perform(get("/api/tpo/companies"))
                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Anonymous user accessing CSRF token bootstrap endpoint -> 200 OK")
        void anonymousCsrfEndpoint_Allowed() throws Exception {
            mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Anonymous user accessing Actuator health probe -> 200 OK")
        void anonymousActuatorHealth_Allowed() throws Exception {
            mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
        }

        @Test
        @DisplayName("Anonymous user accessing Actuator info endpoint -> 200 OK with release info")
        void anonymousActuatorInfo_AllowedWithReleaseMetadata() throws Exception {
            mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("placementdesk-backend"))
                .andExpect(jsonPath("$.app.version").value("0.1.0-RC1"))
                .andExpect(jsonPath("$.app.status").value("RUNNING"));
        }
    }

    // =========================================================================
    // 4. CSRF Protection
    // =========================================================================
    @Nested
    @DisplayName("4. CSRF Protection Verification")
    class CsrfProtectionTests {

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Mutating POST without CSRF token -> 403 Forbidden (CSRF Rejection)")
        void mutatingPost_MissingCsrf_Forbidden() throws Exception {
            mockMvc.perform(post("/api/student/profile/submit")
                    .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Mutating POST with valid CSRF token -> Processed (CSRF check passed)")
        void mutatingPost_ValidCsrf_Accepted() throws Exception {
            ProfileResponse mockProfile = new ProfileResponse(
                101L, "Student One", "CS2026-001", "CSE", "2026", "9876543210",
                Collections.emptySet(), null, null, null,
                com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState.SUBMITTED,
                100, Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
            );
            when(studentProfileService.submit("student1@college.edu")).thenReturn(mockProfile);

            mockMvc.perform(post("/api/student/profile/submit")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Safe read-only GET without CSRF token -> 200 OK (CSRF does not block safe methods)")
        void safeGet_NoCsrf_Allowed() throws Exception {
            ProfileResponse mockProfile = new ProfileResponse(
                101L, "Student One", "CS2026-001", "CSE", "2026", "9876543210",
                Collections.emptySet(), null, null, null,
                com.placementdesk.placementdesk_backend.studentProfile.entity.ProfileState.DRAFT,
                50, Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), Collections.emptyList()
            );
            when(studentProfileService.getMyProfile("student1@college.edu")).thenReturn(mockProfile);

            mockMvc.perform(get("/api/student/profile"))
                .andExpect(status().isOk());
        }
    }

    // =========================================================================
    // 5. Private File Download Protection
    // =========================================================================
    @Nested
    @DisplayName("5. Private File Download Protection")
    class PrivateFileDownloadTests {

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("Single Interview iCalendar (.ics) export requires student ownership and returns text/calendar")
        void singleInterviewIcs_ProtectedByOwnership() throws Exception {
            InterviewAllocation alloc = new InterviewAllocation();
            alloc.setId(5001L);

            when(schedulingAllocationService.getPublishedAllocationForStudent(5001L, "student1@college.edu"))
                .thenReturn(alloc);
            when(calendarIcsService.generateIcsForAllocation(alloc))
                .thenReturn("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nSUMMARY:Interview\r\nEND:VCALENDAR\r\n");

            mockMvc.perform(get("/api/student/schedules/5001/calendar.ics"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/calendar")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("interview-5001.ics")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("BEGIN:VCALENDAR")));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("All-interviews calendar feed (.ics) returns personalized calendar for student")
        void allInterviewsCalendarFeed_Success() throws Exception {
            when(schedulingAllocationService.getPublishedAllocationEntitiesForStudent("student1@college.edu"))
                .thenReturn(List.of());
            when(calendarIcsService.generateIcsForAllocations(any()))
                .thenReturn("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nEND:VCALENDAR\r\n");

            mockMvc.perform(get("/api/student/schedules/calendar.ics"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("text/calendar")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("placement-interviews.ics")));
        }

        @Test
        @WithMockUser(username = "student1@college.edu", roles = {"STUDENT"})
        @DisplayName("TPO CSV applicant export is strictly forbidden for student role -> 403 Forbidden")
        void tpoCsvExport_ForbiddenForStudent() throws Exception {
            mockMvc.perform(get("/api/tpo/drives/1/applicants/export"))
                .andExpect(status().isForbidden());
        }
    }
}
