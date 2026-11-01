package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ResolveReviewItemRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.ReviewWorkItemResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
import com.placementdesk.placementdesk_backend.companyDrive.service.ResultReconciliationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TpoReviewQueueControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DriveRoundService driveRoundService;

    @MockitoBean
    private ResultReconciliationService reconciliationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/review-queue returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getReviewQueue_TpoRole_Returns200() throws Exception {
        var item = new ReviewWorkItemResponse(
                1L, 100L, "Drive Title", "Acme Corp", 1L, 1, "Round 1",
                2L, 2, "Round 2", 50L, "Alice Smith", "student@test.com", "CS-01",
                10L, "DOWNSTREAM_DISCREPANCY", "Inconsistent downstream record", "REQUIRES_REVIEW",
                null, null, null, LocalDateTime.now()
        );

        when(driveRoundService.getReviewWorkQueue(100L)).thenReturn(List.of(item));

        mockMvc.perform(get("/api/tpo/drives/100/review-queue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].issueType").value("DOWNSTREAM_DISCREPANCY"))
                .andExpect(jsonPath("$[0].status").value("REQUIRES_REVIEW"));
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/review-queue returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void getReviewQueue_StudentRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/tpo/drives/100/review-queue"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/review-queue/{itemId}/resolve returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void resolveReviewItem_TpoRole_Returns200() throws Exception {
        var request = new ResolveReviewItemRequest("RESOLVED", "Confirmed elimination");
        var response = new ReviewWorkItemResponse(
                1L, 100L, "Drive Title", "Acme Corp", 1L, 1, "Round 1",
                2L, 2, "Round 2", 50L, "Alice Smith", "student@test.com", "CS-01",
                10L, "DOWNSTREAM_DISCREPANCY", "Inconsistent downstream record", "RESOLVED",
                "Confirmed elimination", "tpo@test.com", LocalDateTime.now(), LocalDateTime.now()
        );

        when(driveRoundService.resolveReviewItem(eq(1L), any(), eq("tpo@test.com"))).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/review-queue/1/resolve")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/review-queue/reconcile triggers reconciliation and returns report")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void triggerReconciliation_TpoRole_Returns200() throws Exception {
        var report = new ResultReconciliationService.ReconciliationReport(1, 10, 0, 0, 0);
        when(reconciliationService.reconcileDrive(100L)).thenReturn(report);

        mockMvc.perform(post("/api/tpo/drives/100/review-queue/reconcile")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.drivesScanned").value(1))
                .andExpect(jsonPath("$.discrepanciesDetected").value(0));
    }
}
