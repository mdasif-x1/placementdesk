package com.placementdesk.placementdesk_backend.offer.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.controller.StudentOfferController;
import com.placementdesk.placementdesk_backend.offer.controller.TpoOfferController;
import com.placementdesk.placementdesk_backend.offer.dto.IssueOfferRequest;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponse;
import com.placementdesk.placementdesk_backend.offer.dto.OfferResponseRequest;
import com.placementdesk.placementdesk_backend.offer.dto.WithdrawOfferRequest;
import java.time.LocalDateTime;
import java.util.Optional;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@DisplayName("T45 & T46: Offer Controllers Access Control and Validation Tests")
class OfferControllerAccessTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OfferService offerService;

    @MockitoBean
    private UserRepository userRepository;

    private MockMvc mockMvc;
    private User tpo;
    private User student;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();

        Role tpoRole = new Role();
        tpoRole.setName("ROLE_TPO");

        Role studentRole = new Role();
        studentRole.setName("ROLE_STUDENT");

        tpo = new User();
        tpo.setId(1L);
        tpo.setEmail("tpo@college.edu");
        tpo.setRole(tpoRole);

        student = new User();
        student.setId(100L);
        student.setEmail("student@college.edu");
        student.setRole(studentRole);

        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpo));
        when(userRepository.findByEmail("student@college.edu")).thenReturn(Optional.of(student));
    }

    @Test
    @WithMockUser(username = "student@college.edu", roles = {"STUDENT"})
    @DisplayName("T45 Security: Students are forbidden from accessing TPO offer issuance endpoint (403)")
    void issueOffer_ForbiddenForStudent() throws Exception {
        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().plusDays(7), null
        );

        mockMvc.perform(post("/api/tpo/offers")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("T45: TPO successfully calls issue offer endpoint")
    void issueOffer_SuccessForTpo() throws Exception {
        IssueOfferRequest request = new IssueOfferRequest(
            50L, 100L, "Software Engineer", "12 LPA", null, null, null, null, null, null, null,
            LocalDateTime.now().plusDays(7), null
        );

        OfferResponse dummyResponse = new OfferResponse(
            1L, 50L, "Acme Corp", "Campus Drive", 100L, "Jane Doe", "jane@college.edu", "CS101",
            "Software Engineer", "12 LPA", null, null, null, null, null, null, "REGULAR",
            LocalDateTime.now().plusDays(7), "ISSUED", 1, null, null, "tpo@college.edu",
            LocalDateTime.now(), LocalDateTime.now(), false
        );

        when(offerService.issueOffer(any(), eq(1L))).thenReturn(dummyResponse);

        mockMvc.perform(post("/api/tpo/offers")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(1L))
            .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("T46 Security: TPO is forbidden from calling student offer response endpoint (403)")
    void respondToOffer_ForbiddenForTpo() throws Exception {
        OfferResponseRequest request = new OfferResponseRequest("ACCEPT", 1, "Accepting");

        mockMvc.perform(post("/api/student/offers/1/respond")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "student@college.edu", roles = {"STUDENT"})
    @DisplayName("T46: Student successfully submits ACCEPT response")
    void respondToOffer_SuccessForStudent() throws Exception {
        OfferResponseRequest request = new OfferResponseRequest("ACCEPT", 1, "Delighted to accept");

        OfferResponse dummyResponse = new OfferResponse(
            1L, 50L, "Acme Corp", "Campus Drive", 100L, "Jane Doe", "jane@college.edu", "CS101",
            "Software Engineer", "12 LPA", null, null, null, null, null, null, "REGULAR",
            LocalDateTime.now().plusDays(7), "ACCEPTED", 1, LocalDateTime.now(), "Delighted to accept", "tpo@college.edu",
            LocalDateTime.now(), LocalDateTime.now(), false
        );

        when(offerService.respondToOffer(eq(1L), any(), eq(100L))).thenReturn(dummyResponse);

        mockMvc.perform(post("/api/student/offers/1/respond")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    @WithMockUser(username = "student@college.edu", roles = {"STUDENT"})
    @DisplayName("T46: Invalid offer response action rejected with 400 Bad Request")
    void respondToOffer_InvalidAction_Rejected() throws Exception {
        OfferResponseRequest request = new OfferResponseRequest("INVALID_ACTION", 1, null);

        mockMvc.perform(post("/api/student/offers/1/respond")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "student@college.edu", roles = {"STUDENT"})
    @DisplayName("T47 Security: Student is strictly forbidden from withdrawing an offer (403 Forbidden)")
    void withdrawOffer_ForbiddenForStudent() throws Exception {
        WithdrawOfferRequest request = new WithdrawOfferRequest("Revocation reason", false);

        mockMvc.perform(post("/api/tpo/offers/1/withdraw")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("T47: TPO successfully withdraws offer")
    void withdrawOffer_SuccessForTpo() throws Exception {
        WithdrawOfferRequest request = new WithdrawOfferRequest("Revocation reason", false);

        OfferResponse dummyResponse = new OfferResponse(
            1L, 50L, "Acme Corp", "Campus Drive", 100L, "Jane Doe", "jane@college.edu", "CS101",
            "Software Engineer", "12 LPA", null, null, null, null, null, null, "REGULAR",
            LocalDateTime.now().plusDays(7), "WITHDRAWN", 1, null, null, "tpo@college.edu",
            LocalDateTime.now(), LocalDateTime.now(), false
        );

        when(offerService.withdrawOffer(eq(1L), any(), eq(1L))).thenReturn(dummyResponse);

        mockMvc.perform(post("/api/tpo/offers/1/withdraw")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("WITHDRAWN"));
    }

    @Test
    @WithMockUser(username = "tpo@college.edu", roles = {"TPO"})
    @DisplayName("T47: Blank withdrawal reason rejected with 400 Bad Request")
    void withdrawOffer_BlankReason_Rejected() throws Exception {
        WithdrawOfferRequest request = new WithdrawOfferRequest("  ", false);

        mockMvc.perform(post("/api/tpo/offers/1/withdraw")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }
}
