package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CreateRoundRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveRoundResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RecordRoundResultRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.RoundParticipantResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveRoundService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TpoDriveRoundControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DriveRoundService driveRoundService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/rounds returns 200 with list of rounds for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getRounds_Success() throws Exception {
        DriveRoundResponse round1 = new DriveRoundResponse(
                1L, 100L, 1, "Online Assessment", "ONLINE_TEST", "DSA test",
                "PREREQUISITE_NONE", "SCHEDULED", false, null, 15, 0, LocalDateTime.now()
        );

        when(driveRoundService.getRoundsForDrive(100L)).thenReturn(List.of(round1));

        mockMvc.perform(get("/api/tpo/drives/100/rounds")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].roundSequence").value(1))
                .andExpect(jsonPath("$[0].name").value("Online Assessment"));
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/rounds returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void getRounds_StudentRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/tpo/drives/100/rounds")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds returns 201 when valid")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void createRound_Success() throws Exception {
        CreateRoundRequest request = new CreateRoundRequest(
                1, "Technical Interview", "TECHNICAL_INTERVIEW", "Live coding session"
        );

        DriveRoundResponse response = new DriveRoundResponse(
                1L, 100L, 1, "Technical Interview", "TECHNICAL_INTERVIEW", "Live coding session",
                "PREREQUISITE_NONE", "SCHEDULED", false, null, 0, 0, LocalDateTime.now()
        );

        when(driveRoundService.createRound(eq(100L), any(CreateRoundRequest.class), any()))
                .thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/rounds")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Technical Interview"));
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/rounds/{roundId}/participants returns 200")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getParticipants_Success() throws Exception {
        RoundParticipantResponse p1 = new RoundParticipantResponse(
                10L, "Alice", "alice@test.com", "CS01", "CS", "2026",
                new BigDecimal("8.50"), 1L, "QUALIFIED", "95", "Great performance"
        );

        when(driveRoundService.getParticipantsForRound(100L, 1L)).thenReturn(List.of(p1));

        mockMvc.perform(get("/api/tpo/drives/100/rounds/1/participants")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value(10))
                .andExpect(jsonPath("$[0].fullName").value("Alice"))
                .andExpect(jsonPath("$[0].qualificationStatus").value("QUALIFIED"));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds/{roundId}/results records results")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void recordResults_Success() throws Exception {
        RecordRoundResultRequest item = new RecordRoundResultRequest(10L, "QUALIFIED", "90", "Good");

        mockMvc.perform(post("/api/tpo/drives/100/rounds/1/results")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(List.of(item))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds/{roundId}/publish publishes results")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void publishResults_Success() throws Exception {
        DriveRoundResponse response = new DriveRoundResponse(
                1L, 100L, 1, "Online Assessment", "ONLINE_TEST", "DSA test",
                "PREREQUISITE_NONE", "COMPLETED", true, LocalDateTime.now(), 15, 10, LocalDateTime.now()
        );

        when(driveRoundService.publishRoundResults(eq(100L), eq(1L), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/rounds/1/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultsPublished").value(true));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds/{roundId}/publish when already published returns 409 Conflict")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void publishResults_whenAlreadyPublished_returns409Conflict() throws Exception {
        when(driveRoundService.publishRoundResults(eq(100L), eq(1L), any()))
                .thenThrow(new IllegalStateException("Round results are already published"));

        mockMvc.perform(post("/api/tpo/drives/100/rounds/1/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Round results are already published"));
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/rounds/{roundId}/preview returns 200 with preview distribution")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getPreview_Success() throws Exception {
        com.placementdesk.placementdesk_backend.companyDrive.dto.RoundPreviewResponse preview =
                new com.placementdesk.placementdesk_backend.companyDrive.dto.RoundPreviewResponse(
                        100L, 1L, 1, "Online Assessment", 10, 8, 2, 6, 2, 0, 0, 0,
                        List.of("2 candidate(s) still have PENDING status")
                );

        when(driveRoundService.getRoundPreview(100L, 1L)).thenReturn(preview);

        mockMvc.perform(get("/api/tpo/drives/100/rounds/1/preview")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roundId").value(1))
                .andExpect(jsonPath("$.totalParticipants").value(10))
                .andExpect(jsonPath("$.evaluatedCount").value(8))
                .andExpect(jsonPath("$.unevaluatedCount").value(2))
                .andExpect(jsonPath("$.shortlistedCount").value(6))
                .andExpect(jsonPath("$.warnings[0]").value("2 candidate(s) still have PENDING status"));
    }

    @Test
    @DisplayName("PUT /api/tpo/drives/{driveId}/rounds/{roundId} updates round details successfully for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void updateRound_Success() throws Exception {
        com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest request =
                new com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest(
                        "Updated Assessment", "ONLINE_TEST", "Updated description"
                );

        DriveRoundResponse response = new DriveRoundResponse(
                1L, 100L, 1, "Updated Assessment", "ONLINE_TEST", "Updated description",
                "PREREQUISITE_NONE", "SCHEDULED", false, null, 15, 0, LocalDateTime.now()
        );

        when(driveRoundService.updateRound(eq(100L), eq(1L), any(), any())).thenReturn(response);

        mockMvc.perform(put("/api/tpo/drives/100/rounds/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Assessment"));
    }

    @Test
    @DisplayName("PUT /api/tpo/drives/{driveId}/rounds/{roundId} returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void updateRound_StudentRole_Returns403() throws Exception {
        com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest request =
                new com.placementdesk.placementdesk_backend.companyDrive.dto.UpdateRoundRequest(
                        "Updated Assessment", "ONLINE_TEST", "Updated description"
                );

        mockMvc.perform(put("/api/tpo/drives/100/rounds/1")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds/{roundId}/publish returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void publishResults_StudentRole_Returns403() throws Exception {
        mockMvc.perform(post("/api/tpo/drives/100/rounds/1/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds/{roundId}/results/{resultId}/correct returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void correctResult_TpoRole_Returns200() throws Exception {
        var request = new com.placementdesk.placementdesk_backend.companyDrive.dto.CorrectRoundResultRequest(
                "REJECTED", "45", "Moderation score update", 1
        );

        var response = new com.placementdesk.placementdesk_backend.companyDrive.dto.ResultCorrectionResponse(
                1L, 10L, 1L, 1, "Technical Round", 50L, "Alice Smith", "student@test.com", "CS-01",
                2, "QUALIFIED", "REJECTED", "85", "45", "Moderation score update", "tpo@test.com", LocalDateTime.now()
        );

        when(driveRoundService.correctResult(eq(100L), eq(1L), eq(10L), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/rounds/1/results/10/correct")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newStatus").value("REJECTED"))
                .andExpect(jsonPath("$.versionNumber").value(2));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/rounds/{roundId}/results/{resultId}/correct returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void correctResult_StudentRole_Returns403() throws Exception {
        var request = new com.placementdesk.placementdesk_backend.companyDrive.dto.CorrectRoundResultRequest(
                "REJECTED", "45", "Moderation score update", 1
        );

        mockMvc.perform(post("/api/tpo/drives/100/rounds/1/results/10/correct")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/rounds/{roundId}/results/{resultId}/corrections returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getCorrections_TpoRole_Returns200() throws Exception {
        var response = new com.placementdesk.placementdesk_backend.companyDrive.dto.ResultCorrectionResponse(
                1L, 10L, 1L, 1, "Technical Round", 50L, "Alice Smith", "student@test.com", "CS-01",
                2, "QUALIFIED", "REJECTED", "85", "45", "Moderation score update", "tpo@test.com", LocalDateTime.now()
        );

        when(driveRoundService.getCorrectionsForResult(eq(100L), eq(1L), eq(10L))).thenReturn(List.of(response));

        mockMvc.perform(get("/api/tpo/drives/100/rounds/1/results/10/corrections"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].versionNumber").value(2))
                .andExpect(jsonPath("$[0].oldStatus").value("QUALIFIED"));
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/rounds/{roundId}/results/{resultId}/corrections returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void getCorrections_StudentRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/tpo/drives/100/rounds/1/results/10/corrections"))
                .andExpect(status().isForbidden());
    }
}
