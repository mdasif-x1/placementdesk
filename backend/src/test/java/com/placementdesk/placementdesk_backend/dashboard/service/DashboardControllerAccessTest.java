package com.placementdesk.placementdesk_backend.dashboard.service;

import com.placementdesk.placementdesk_backend.dashboard.dto.StudentDashboardSummaryResponse;
import com.placementdesk.placementdesk_backend.dashboard.dto.TpoDashboardSummaryResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Collections;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("T49: Dashboard Controllers Access Control Tests")
class DashboardControllerAccessTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private DashboardService dashboardService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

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
    @WithMockUser(username = "student@kit.ac.in", roles = {"STUDENT"})
    @DisplayName("Student accessing student dashboard summary -> 200 OK")
    void studentAccessingStudentDashboard_Ok() throws Exception {
        StudentDashboardSummaryResponse mockResponse = new StudentDashboardSummaryResponse(
            new StudentDashboardSummaryResponse.ProfileSummaryDto("SUBMITTED", 100, true, Collections.emptyList(), "Profile ready", "/profile"),
            new StudentDashboardSummaryResponse.AcademicSummaryDto("VERIFIED", "Verified", false, "/academics"),
            new StudentDashboardSummaryResponse.ActiveDrivesSummaryDto(2L, 0L, "/drives"),
            new StudentDashboardSummaryResponse.UpcomingScheduleSummaryDto(0L, null, "/schedules"),
            new StudentDashboardSummaryResponse.OffersSummaryDto(0L, 0L, false, null, "/offers")
        );
        when(dashboardService.getStudentDashboardSummary(anyString())).thenReturn(mockResponse);

        mockMvc.perform(get("/api/student/dashboard/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profile.completenessPercentage").value(100))
            .andExpect(jsonPath("$.academics.status").value("VERIFIED"))
            .andExpect(jsonPath("$.activeDrives.eligibleCount").value(2));
    }

    @Test
    @WithMockUser(username = "student@kit.ac.in", roles = {"STUDENT"})
    @DisplayName("Student accessing TPO dashboard summary -> 403 Forbidden")
    void studentAccessingTpoDashboard_Forbidden() throws Exception {
        mockMvc.perform(get("/api/tpo/dashboard/summary"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "tpo@kit.ac.in", roles = {"TPO"})
    @DisplayName("TPO accessing TPO dashboard summary -> 200 OK")
    void tpoAccessingTpoDashboard_Ok() throws Exception {
        TpoDashboardSummaryResponse mockResponse = new TpoDashboardSummaryResponse(
            new TpoDashboardSummaryResponse.AccountApprovalsSummaryDto(5L, "Review 5 pending accounts", "/admin/students?state=pending"),
            new TpoDashboardSummaryResponse.AcademicReviewsSummaryDto(2L, 1L, 3L, "Review 3 submissions", "/admin/academics?status=SUBMITTED"),
            new TpoDashboardSummaryResponse.DrivesSummaryDto(4L, 1L, 2L, "1 draft drive awaiting publication", "/tpo/drive-drafts"),
            new TpoDashboardSummaryResponse.ReliabilitySummaryDto(0L, false, "Zero operational issues", "/tpo/failed-work?status=OPEN"),
            new TpoDashboardSummaryResponse.OffersSummaryDto(2L, 10L, 1L, "2 active offers awaiting decision", "/tpo/offers?status=ISSUED"),
            new TpoDashboardSummaryResponse.OperationsSummaryDto(1L, 5L, "1 session active today", "/tpo/placement-day")
        );
        when(dashboardService.getTpoDashboardSummary()).thenReturn(mockResponse);

        mockMvc.perform(get("/api/tpo/dashboard/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountApprovals.pendingCount").value(5))
            .andExpect(jsonPath("$.academicReviews.totalPendingCount").value(3))
            .andExpect(jsonPath("$.drives.activePublishedCount").value(4));
    }

    @Test
    @WithMockUser(username = "tpo@kit.ac.in", roles = {"TPO"})
    @DisplayName("TPO accessing student dashboard summary -> 403 Forbidden")
    void tpoAccessingStudentDashboard_Forbidden() throws Exception {
        mockMvc.perform(get("/api/student/dashboard/summary"))
            .andExpect(status().isForbidden());
    }
}
