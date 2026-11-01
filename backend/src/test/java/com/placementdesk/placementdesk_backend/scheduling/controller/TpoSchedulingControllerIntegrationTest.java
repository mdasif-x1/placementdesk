package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.scheduling.dto.AddPanelMemberRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.AvailabilitySlotResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAvailabilitySlotRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreatePanelRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateRoomRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.PanelMemberResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.PanelResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.RoomResponse;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingResourceService;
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
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TpoSchedulingControllerIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SchedulingResourceService schedulingService;

    @MockitoBean
    private com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService allocationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    // =========================================================================
    // ROOM ENDPOINT SECURITY & VALIDATION
    // =========================================================================

    @Test
    @DisplayName("POST /api/tpo/scheduling/rooms returns 201 for TPO user")
    @WithMockUser(username = "tpo@placementdesk.com", roles = "TPO")
    void testCreateRoomAsTpo() throws Exception {
        CreateRoomRequest request = new CreateRoomRequest("Lab A", "Block 1", null, 2, "Note");
        RoomResponse response = new RoomResponse(
            1L, "Lab A", "Block 1", null, 2, true, "Note",
            LocalDateTime.now(), LocalDateTime.now()
        );

        when(schedulingService.createRoom(any(CreateRoomRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/tpo/scheduling/rooms")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.name").value("Lab A"))
            .andExpect(jsonPath("$.capacity").value(2));
    }

    @Test
    @DisplayName("POST /api/tpo/scheduling/rooms returns 403 Forbidden for STUDENT user")
    @WithMockUser(username = "student@placementdesk.com", roles = "STUDENT")
    void testCreateRoomAsStudentForbidden() throws Exception {
        CreateRoomRequest request = new CreateRoomRequest("Lab B", "Block 1", null, 2, null);

        mockMvc.perform(post("/api/tpo/scheduling/rooms")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /api/tpo/scheduling/rooms returns 401/403 for unauthenticated user")
    void testGetRoomsUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/tpo/scheduling/rooms"))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/scheduling/rooms returns 400 Bad Request when capacity is missing or < 1")
    @WithMockUser(username = "tpo@placementdesk.com", roles = "TPO")
    void testCreateRoomValidationFailure() throws Exception {
        // Missing name and capacity 0
        String invalidJson = """
            {
                "name": "",
                "capacity": 0
            }
            """;

        mockMvc.perform(post("/api/tpo/scheduling/rooms")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidJson))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").exists());
    }

    // =========================================================================
    // PANEL ENDPOINTS
    // =========================================================================

    @Test
    @DisplayName("GET /api/tpo/scheduling/panels returns 200 for TPO")
    @WithMockUser(username = "tpo@placementdesk.com", roles = "TPO")
    void testGetPanelsAsTpo() throws Exception {
        PanelResponse panel = new PanelResponse(
            1L, 10L, "Drive 1", null, null, "Tech Panel 1", "Desc",
            true, 2, List.of(), LocalDateTime.now(), LocalDateTime.now()
        );

        when(schedulingService.getAllPanels(null, null, false)).thenReturn(List.of(panel));

        mockMvc.perform(get("/api/tpo/scheduling/panels"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Tech Panel 1"))
            .andExpect(jsonPath("$[0].driveTitle").value("Drive 1"));
    }

    // =========================================================================
    // AVAILABILITY OVERLAP CONTROLLER BEHAVIOR
    // =========================================================================

    @Test
    @DisplayName("POST /api/tpo/scheduling/members/{id}/availability returns 400 when service rejects overlap")
    @WithMockUser(username = "tpo@placementdesk.com", roles = "TPO")
    void testAddAvailabilityOverlapReturns400() throws Exception {
        CreateAvailabilitySlotRequest request = new CreateAvailabilitySlotRequest(
            LocalDateTime.of(2026, 10, 25, 10, 0),
            LocalDateTime.of(2026, 10, 25, 12, 0),
            "Slot"
        );

        when(schedulingService.addAvailabilitySlot(eq(5L), any(CreateAvailabilitySlotRequest.class)))
            .thenThrow(new IllegalArgumentException("Availability slot overlaps with existing active slot"));

        mockMvc.perform(post("/api/tpo/scheduling/members/5/availability")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Bad Request"))
            .andExpect(jsonPath("$.message").value("Availability slot overlaps with existing active slot"));
    }
}
