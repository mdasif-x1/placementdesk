package com.placementdesk.placementdesk_backend.studentResume.controller;

import com.placementdesk.placementdesk_backend.studentResume.dto.StudentResumeResponse;
import com.placementdesk.placementdesk_backend.studentResume.exception.ResumeUploadException;
import com.placementdesk.placementdesk_backend.studentResume.service.StudentResumeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class StudentResumeControllerTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private StudentResumeService resumeService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    @Test
    @WithMockUser(username = "student@example.com", roles = "STUDENT")
    @DisplayName("Authorized student resume upload succeeds and returns 200 OK")
    void authorizedStudentUpload_Success() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "resume.pdf",
            "application/pdf",
            "%PDF-1.4 sample content".getBytes()
        );

        StudentResumeResponse response = new StudentResumeResponse(
            1L,
            1,
            "resume.pdf",
            "application/pdf",
            "hash123",
            1024L,
            LocalDateTime.now(),
            true
        );

        when(resumeService.uploadResume(eq("student@example.com"), any()))
            .thenReturn(response);

        mockMvc.perform(multipart("/api/student/resumes")
                .file(file)
                .with(csrf()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.versionNumber").value(1))
            .andExpect(jsonPath("$.originalFileName").value("resume.pdf"))
            .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    @DisplayName("Anonymous resume upload is rejected with 403 Forbidden and human-readable message")
    void anonymousUpload_Forbidden() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "resume.pdf",
            "application/pdf",
            "%PDF-1.4 sample content".getBytes()
        );

        mockMvc.perform(multipart("/api/student/resumes")
                .file(file)
                .with(csrf()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("You don't have permission to perform this action."));
    }

    @Test
    @WithMockUser(username = "tpo@example.com", roles = "TPO")
    @DisplayName("TPO account uploading to student endpoint is rejected with 403 Forbidden")
    void tpoUploadToStudentEndpoint_Forbidden() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "resume.pdf",
            "application/pdf",
            "%PDF-1.4 sample content".getBytes()
        );

        mockMvc.perform(multipart("/api/student/resumes")
                .file(file)
                .with(csrf()))
            .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "student@example.com", roles = "STUDENT")
    @DisplayName("Non-PDF file upload returns 400 Bad Request with 'Please upload a PDF file.'")
    void nonPdfUpload_BadRequest() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "notes.txt",
            "text/plain",
            "plain text".getBytes()
        );

        when(resumeService.uploadResume(eq("student@example.com"), any()))
            .thenThrow(new IllegalArgumentException("Please upload a PDF file."));

        mockMvc.perform(multipart("/api/student/resumes")
                .file(file)
                .with(csrf()))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Please upload a PDF file."));
    }

    @Test
    @WithMockUser(username = "student@example.com", roles = "STUDENT")
    @DisplayName("Supabase storage failure returns 500 with user-friendly retry message")
    void storageFailure_InternalServerError() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "resume.pdf",
            "application/pdf",
            "%PDF-1.4 sample content".getBytes()
        );

        when(resumeService.uploadResume(eq("student@example.com"), any()))
            .thenThrow(new ResumeUploadException("We couldn't upload your resume right now. Please try again."));

        mockMvc.perform(multipart("/api/student/resumes")
                .file(file)
                .with(csrf()))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.message").value("We couldn't upload your resume right now. Please try again."));
    }
}

