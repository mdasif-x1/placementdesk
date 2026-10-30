package com.placementdesk.placementdesk_backend.notification.controller;

import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.notification.dto.NotificationResponse;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class StudentNotificationControllerTest {

    @Autowired
    private WebApplicationContext context;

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
    @WithMockUser(roles = "STUDENT")
    @DisplayName("Authenticated student can fetch unread count")
    void studentCanGetUnreadCount() throws Exception {
        when(service.getUnreadNotificationCountByEmail(any())).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/unread-count")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadCount").value(3));
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    @DisplayName("Authenticated student can fetch their notifications")
    void studentCanGetNotifications() throws Exception {
        NotificationResponse notif = new NotificationResponse(
            1L, "Drive Update", "Interview shortlisted", "DRIVE", "DELIVERED",
            null, null, Instant.now()
        );
        when(service.getStudentNotificationsByEmail(any(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(notif)));

        mockMvc.perform(get("/api/notifications")
                .accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].title").value("Drive Update"))
            .andExpect(jsonPath("$.content[0].status").value("DELIVERED"));
    }

    @Test
    @WithMockUser(roles = "TPO")
    @DisplayName("TPO user is forbidden from student notifications")
    void tpoForbiddenFromStudentNotifications() throws Exception {
        mockMvc.perform(get("/api/notifications/unread-count"))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthenticated request is rejected")
    void unauthenticatedRequestRejected() throws Exception {
        mockMvc.perform(get("/api/notifications/unread-count"))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    @DisplayName("Modifying another student's notification returns 403 Forbidden")
    void studentCannotModifyAnotherStudentsNotificationReturnsForbidden() throws Exception {
        doThrow(new org.springframework.security.access.AccessDeniedException("Cannot modify notification belonging to another user"))
            .when(service).markNotificationAsReadByEmail(eq(99L), any());

        mockMvc.perform(post("/api/notifications/99/read")
                .with(csrf()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.message").value("Cannot modify notification belonging to another user"));

        doThrow(new org.springframework.security.access.AccessDeniedException("Cannot modify notification belonging to another user"))
            .when(service).markNotificationAsAcknowledgedByEmail(eq(99L), any());

        mockMvc.perform(post("/api/notifications/99/acknowledge")
                .with(csrf()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.message").value("Cannot modify notification belonging to another user"));
    }
}
