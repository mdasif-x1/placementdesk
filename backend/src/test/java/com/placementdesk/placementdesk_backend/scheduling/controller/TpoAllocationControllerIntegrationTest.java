package com.placementdesk.placementdesk_backend.scheduling.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.scheduling.dto.AllocationResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckRequest;
import com.placementdesk.placementdesk_backend.scheduling.dto.ConflictCheckResponse;
import com.placementdesk.placementdesk_backend.scheduling.dto.CreateAllocationRequest;
import com.placementdesk.placementdesk_backend.scheduling.exception.SchedulingConflictException;
import com.placementdesk.placementdesk_backend.scheduling.service.SchedulingAllocationService;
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
import static org.mockito.ArgumentMatchers.anyString;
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
class TpoAllocationControllerIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private SchedulingResourceService schedulingService;

    @MockitoBean
    private SchedulingAllocationService allocationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("POST /api/tpo/scheduling/allocations by TPO returns 201 Created on valid request")
    void createAllocation_AsTpo_Returns201Created() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 10, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 10, 10, 45);

        CreateAllocationRequest request = new CreateAllocationRequest(
            1L, 2L, 3L, 4L, 5L, 6L, start, end, "Technical interview"
        );

        AllocationResponse response = new AllocationResponse(
            100L, 1L, "Drive Title", 2L, "Technical Round", 1,
            10L, 3L, "John Doe", "john@college.edu", "CS101",
            4L, "Panel A", 5L, "Dr. Smith", "smith@college.edu",
            6L, "Room 101", "Block A", 2,
            start, end, "SCHEDULED", false, 1, "MANUAL", "ACCEPTED", "Technical interview",
            LocalDateTime.now(), LocalDateTime.now()
        );

        when(allocationService.allocateInterviewWithRetry(any(CreateAllocationRequest.class), anyString()))
            .thenReturn(response);

        mockMvc.perform(post("/api/tpo/scheduling/allocations")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(100))
            .andExpect(jsonPath("$.studentEmail").value("john@college.edu"))
            .andExpect(jsonPath("$.roomName").value("Room 101"))
            .andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("POST /api/tpo/scheduling/allocations with conflict returns 409 Conflict with structured type")
    void createAllocation_WithConflict_Returns409ConflictWithPayload() throws Exception {
        CreateAllocationRequest request = new CreateAllocationRequest(
            1L, 2L, 3L, 4L, 5L, 6L,
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 10, 45),
            "Conflicting slot"
        );

        when(allocationService.allocateInterviewWithRetry(any(CreateAllocationRequest.class), anyString()))
            .thenThrow(new SchedulingConflictException("ROOM_CONFLICT", "Room 'Room 101' is already booked"));

        mockMvc.perform(post("/api/tpo/scheduling/allocations")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.conflictType").value("ROOM_CONFLICT"))
            .andExpect(jsonPath("$.message").value("Room 'Room 101' is already booked"));
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("POST /api/tpo/scheduling/allocations/check-conflict returns 200 OK with conflict details")
    void checkConflict_Returns200WithResult() throws Exception {
        ConflictCheckRequest request = new ConflictCheckRequest(
            1L, 2L, 3L, 4L, 5L, 6L,
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 10, 45),
            null
        );

        ConflictCheckResponse response = ConflictCheckResponse.conflict(
            "STUDENT_CONFLICT",
            "Student has another interview",
            List.of("Existing interview in Room 202 from 10:00 to 10:30")
        );

        when(allocationService.checkConflict(any(ConflictCheckRequest.class)))
            .thenReturn(response);

        mockMvc.perform(post("/api/tpo/scheduling/allocations/check-conflict")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.hasConflict").value(true))
            .andExpect(jsonPath("$.conflictType").value("STUDENT_CONFLICT"));
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("GET /api/tpo/scheduling/rounds/{roundId}/allocations returns 200 OK")
    void getAllocationsForRound_Returns200() throws Exception {
        when(allocationService.getAllocationsForRound(2L)).thenReturn(List.of());

        mockMvc.perform(get("/api/tpo/scheduling/rounds/2/allocations"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray());
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("POST /api/tpo/scheduling/allocations/{id}/cancel returns 200 OK")
    void cancelAllocation_Returns200() throws Exception {
        AllocationResponse response = new AllocationResponse(
            100L, 1L, "Drive Title", 2L, "Round 1", 1, 10L, 3L,
            "John Doe", "john@college.edu", "CS101", 4L, "Panel", null, null, null,
            6L, "Room", "Building", 2,
            LocalDateTime.now(), LocalDateTime.now().plusHours(1),
            "CANCELLED", false, 1, "MANUAL", "ACCEPTED", "Cancelled", LocalDateTime.now(), LocalDateTime.now()
        );

        when(allocationService.cancelAllocation(eq(100L), any(), anyString()))
            .thenReturn(response);

        mockMvc.perform(post("/api/tpo/scheduling/allocations/100/cancel")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "Rescheduling"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    @WithMockUser(username = "student@college.edu", roles = {"STUDENT"})
    @DisplayName("POST /api/tpo/scheduling/allocations by student returns 403 Forbidden")
    void createAllocation_AsStudent_Returns403Forbidden() throws Exception {
        CreateAllocationRequest request = new CreateAllocationRequest(
            1L, 2L, 3L, 4L, null, 6L,
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 10, 45),
            "Notes"
        );

        mockMvc.perform(post("/api/tpo/scheduling/allocations")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /api/tpo/scheduling/allocations unauthenticated returns 403 Forbidden")
    void createAllocation_Unauthenticated_Returns403Forbidden() throws Exception {
        CreateAllocationRequest request = new CreateAllocationRequest(
            1L, 2L, 3L, 4L, null, 6L,
            LocalDateTime.of(2026, 11, 10, 10, 0),
            LocalDateTime.of(2026, 11, 10, 10, 45),
            "Notes"
        );

        mockMvc.perform(post("/api/tpo/scheduling/allocations")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }
}
