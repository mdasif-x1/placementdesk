package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDeadlineExtensionRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleAuditResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.DriveLifecycleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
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
class TpoDriveLifecycleControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private DriveLifecycleService driveLifecycleService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("GET /api/tpo/drives returns 200 with page of drives for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void listLifecycleDrives_Success() throws Exception {
        when(driveLifecycleService.listLifecycleDrives(any(), any(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        mockMvc.perform(get("/api/tpo/drives")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tpo/drives returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void listLifecycleDrives_StudentRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/tpo/drives")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/publish returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void publishDrive_Success() throws Exception {
        DriveLifecycleResponse response = new DriveLifecycleResponse(
                100L, "Software Engineer Drive", "PUBLISHED", 1, LocalDateTime.now().plusDays(7)
        );

        when(driveLifecycleService.publishDrive(eq(100L), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/publish returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void publishDrive_StudentRole_Returns403() throws Exception {
        mockMvc.perform(post("/api/tpo/drives/100/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/close returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void closeDrive_Success() throws Exception {
        DriveLifecycleRequest request = new DriveLifecycleRequest("Applications completed");
        DriveLifecycleResponse response = new DriveLifecycleResponse(
                100L, "Software Engineer Drive", "CLOSED", 1, LocalDateTime.now().minusDays(1)
        );

        when(driveLifecycleService.closeDrive(eq(100L), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/close")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/close returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void closeDrive_StudentRole_Returns403() throws Exception {
        DriveLifecycleRequest request = new DriveLifecycleRequest("Applications completed");

        mockMvc.perform(post("/api/tpo/drives/100/close")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/cancel returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void cancelDrive_Success() throws Exception {
        DriveLifecycleRequest request = new DriveLifecycleRequest("Company cancelled visit");
        DriveLifecycleResponse response = new DriveLifecycleResponse(
                100L, "Software Engineer Drive", "CANCELLED", 1, LocalDateTime.now().plusDays(2)
        );

        when(driveLifecycleService.cancelDrive(eq(100L), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/cancel")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/cancel returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void cancelDrive_StudentRole_Returns403() throws Exception {
        DriveLifecycleRequest request = new DriveLifecycleRequest("Company cancelled visit");

        mockMvc.perform(post("/api/tpo/drives/100/cancel")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/extend-deadline returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void extendDeadline_Success() throws Exception {
        LocalDateTime newDeadline = LocalDateTime.now().plusDays(10);
        DriveDeadlineExtensionRequest request = new DriveDeadlineExtensionRequest(
                newDeadline, "Extended upon student request"
        );
        DriveLifecycleResponse response = new DriveLifecycleResponse(
                100L, "Software Engineer Drive", "PUBLISHED", 1, newDeadline
        );

        when(driveLifecycleService.extendDeadline(eq(100L), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/drives/100/extend-deadline")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    @DisplayName("POST /api/tpo/drives/{driveId}/extend-deadline returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void extendDeadline_StudentRole_Returns403() throws Exception {
        LocalDateTime newDeadline = LocalDateTime.now().plusDays(10);
        DriveDeadlineExtensionRequest request = new DriveDeadlineExtensionRequest(
                newDeadline, "Extended upon student request"
        );

        mockMvc.perform(post("/api/tpo/drives/100/extend-deadline")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/history returns 200 for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getDriveHistory_Success() throws Exception {
        when(driveLifecycleService.getDriveHistory(100L)).thenReturn(List.of());

        mockMvc.perform(get("/api/tpo/drives/100/history")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /api/tpo/drives/{driveId}/history returns 403 Forbidden for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void getDriveHistory_StudentRole_Returns403() throws Exception {
        mockMvc.perform(get("/api/tpo/drives/100/history")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }
}
