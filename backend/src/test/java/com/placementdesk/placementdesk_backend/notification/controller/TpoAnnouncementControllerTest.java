package com.placementdesk.placementdesk_backend.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.notification.dto.AnnouncementResponse;
import com.placementdesk.placementdesk_backend.notification.dto.CreateAnnouncementRequest;
import com.placementdesk.placementdesk_backend.notification.service.NotificationAndAnnouncementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class TpoAnnouncementControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private NotificationAndAnnouncementService service;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    @Test
    @WithMockUser(roles = "TPO")
    @DisplayName("Authenticated TPO can broadcast announcement")
    void tpoCanCreateAnnouncement() throws Exception {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Campus Placement Drive",
            "Drive scheduled for next Monday",
            "ALL",
            null,
            null,
            null,
            false
        );

        AnnouncementResponse response = new AnnouncementResponse(
            10L, "Campus Placement Drive", "Drive scheduled for next Monday",
            "ALL", null, null, null, "admin@college.edu", Instant.now()
        );
        when(service.createAnnouncementByEmail(any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/tpo/announcements")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(10))
            .andExpect(jsonPath("$.title").value("Campus Placement Drive"));
    }

    @Test
    @WithMockUser(roles = "TPO")
    @DisplayName("Authenticated TPO can list historical announcements")
    void tpoCanListAnnouncements() throws Exception {
        AnnouncementResponse item = new AnnouncementResponse(
            11L, "History Item", "Body", "BRANCH", "CSE", null, null, "admin@college.edu", Instant.now()
        );
        when(service.getTpoAnnouncements(any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(item)));

        mockMvc.perform(get("/api/tpo/announcements")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value(11))
            .andExpect(jsonPath("$.content[0].targetBranch").value("CSE"));
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    @DisplayName("Student is forbidden from creating announcements")
    void studentForbiddenFromCreatingAnnouncements() throws Exception {
        CreateAnnouncementRequest request = new CreateAnnouncementRequest(
            "Fake Notice", "Body", "ALL", null, null, null, false
        );

        mockMvc.perform(post("/api/tpo/announcements")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthenticated request is rejected")
    void unauthenticatedRequestRejected() throws Exception {
        mockMvc.perform(get("/api/tpo/announcements"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "TPO")
    @DisplayName("Validation fails when title is blank")
    void validationFailsOnBlankTitle() throws Exception {
        CreateAnnouncementRequest invalid = new CreateAnnouncementRequest(
            "", // Blank title violates @NotBlank
            "Message body",
            "ALL",
            null,
            null,
            null,
            false
        );

        mockMvc.perform(post("/api/tpo/announcements")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalid)))
            .andExpect(status().isBadRequest());
    }
}
