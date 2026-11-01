package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveApplicationTimelineResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentRoundTimelineItem;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class StudentApplicationControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DriveApplicationService driveApplicationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("GET /api/student/applications/{id}/timeline returns 200 with enriched timeline and no leaked TPO remarks")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void getTimeline_Success_NoRemarksLeaked() throws Exception {
        StudentRoundTimelineItem round1 = new StudentRoundTimelineItem(
            501L,
            1,
            "Online Coding Assessment",
            "ONLINE_TEST",
            "Data structures and algorithms",
            "COMPLETED",
            true,
            LocalDateTime.now().minusDays(1),
            "QUALIFIED",
            "92/100",
            "Qualified for next round",
            "You have advanced to Round 2. Prepare for upcoming schedule."
        );

        DriveApplicationTimelineResponse response = new DriveApplicationTimelineResponse(
            1001L,
            100L,
            "Acme Tech",
            "Software Development Engineer",
            "Full Stack",
            "Bangalore",
            "SHORTLISTED",
            LocalDateTime.now().minusDays(3),
            null,
            null,
            1,
            1L,
            2L,
            List.of(round1),
            List.of()
        );

        when(driveApplicationService.getStudentApplicationTimeline(eq(1001L), eq("student@test.com")))
            .thenReturn(response);

        mockMvc.perform(get("/api/student/applications/1001/timeline")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value(1001))
                .andExpect(jsonPath("$.companyName").value("Acme Tech"))
                .andExpect(jsonPath("$.role").value("Full Stack"))
                .andExpect(jsonPath("$.rounds", hasSize(1)))
                .andExpect(jsonPath("$.rounds[0].roundName").value("Online Coding Assessment"))
                .andExpect(jsonPath("$.rounds[0].displayCopy").value("Qualified for next round"))
                .andExpect(jsonPath("$.rounds[0].studentScore").value("92/100"))
                // STRICT SECURITY: Verify private notes/remarks do NOT exist anywhere in the payload
                .andExpect(jsonPath("$.rounds[0].remarks").doesNotExist())
                .andExpect(jsonPath("$.rounds[0].note").doesNotExist())
                .andExpect(jsonPath("$.rounds[0].tpoRemarks").doesNotExist());
    }

    @Test
    @DisplayName("GET /api/student/applications/{id}/timeline returns 403 Forbidden for non-student users")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getTimeline_ForbiddenForTpo() throws Exception {
        mockMvc.perform(get("/api/student/applications/1001/timeline")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/student/applications/{id}/timeline returns 400 when service rejects non-owner")
    @WithMockUser(username = "other@test.com", roles = "STUDENT")
    void getTimeline_RejectedForNonOwner() throws Exception {
        when(driveApplicationService.getStudentApplicationTimeline(eq(999L), eq("other@test.com")))
            .thenThrow(new IllegalArgumentException("Application not found"));

        mockMvc.perform(get("/api/student/applications/999/timeline")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Application not found"));
    }
}
