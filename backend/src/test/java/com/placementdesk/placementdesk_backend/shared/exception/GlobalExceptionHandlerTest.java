package com.placementdesk.placementdesk_backend.shared.exception;

import com.placementdesk.placementdesk_backend.studentResume.exception.ResumeUploadException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.NoSuchElementException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @RestController
    static class TestController {

        @GetMapping("/test/bad-request")
        void badRequest() {
            throw new IllegalArgumentException("Invalid input parameter");
        }

        @GetMapping("/test/unauthorized")
        void unauthorized() {
            throw new BadCredentialsException("Bad credentials");
        }

        @GetMapping("/test/forbidden")
        void forbidden(@RequestParam(value = "custom", required = false) Boolean custom) {
            if (Boolean.TRUE.equals(custom)) {
                throw new AccessDeniedException("Only student accounts can access student resumes");
            }
            throw new AccessDeniedException("Access Denied");
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new NoSuchElementException("Drive not found");
        }

        @GetMapping("/test/conflict")
        void conflict() {
            throw new IllegalStateException("Drive application is already closed");
        }

        @GetMapping("/test/duplicate-apply")
        void duplicateApply() {
            throw new DataIntegrityViolationException("Duplicate entry for key UQ_DRIVE_APPLICATION_STUDENT");
        }

        @GetMapping("/test/payload-too-large")
        void payloadTooLarge() {
            throw new MaxUploadSizeExceededException(5L * 1024 * 1024);
        }

        @GetMapping("/test/unsupported-media-type")
        void unsupportedMedia() throws HttpMediaTypeNotSupportedException {
            throw new HttpMediaTypeNotSupportedException(MediaType.IMAGE_PNG, java.util.List.of(MediaType.APPLICATION_PDF));
        }

        @GetMapping("/test/resume-upload-error")
        void resumeUploadError() {
            throw new ResumeUploadException("We couldn't upload your resume right now. Please try again.");
        }

        @GetMapping("/test/generic-exception")
        void genericException() {
            throw new RuntimeException("NullPointerException at com.placementdesk.SecretInternalClass");
        }
    }

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();
    }

    @Test
    @DisplayName("400 Bad Request returns validation message")
    void handleBadRequest_400() throws Exception {
        mockMvc.perform(get("/test/bad-request"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Invalid input parameter"));
    }

    @Test
    @DisplayName("401 Unauthorized returns session expired message")
    void handleUnauthorized_401() throws Exception {
        mockMvc.perform(get("/test/unauthorized"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
            .andExpect(jsonPath("$.message").value("Your session has expired. Please log in again."));
    }

    @Test
    @DisplayName("403 Forbidden with generic Access Denied returns standard permission message")
    void handleForbidden_Generic_403() throws Exception {
        mockMvc.perform(get("/test/forbidden"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.message").value("You don't have permission to perform this action."));
    }

    @Test
    @DisplayName("403 Forbidden with contextual message preserves specific permission message")
    void handleForbidden_Custom_403() throws Exception {
        mockMvc.perform(get("/test/forbidden?custom=true"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.message").value("Only student accounts can access student resumes"));
    }

    @Test
    @DisplayName("404 Not Found returns contextual not found message")
    void handleNotFound_404() throws Exception {
        mockMvc.perform(get("/test/not-found"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.message").value("Drive not found"));
    }

    @Test
    @DisplayName("409 Conflict returns state conflict message")
    void handleConflict_409() throws Exception {
        mockMvc.perform(get("/test/conflict"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.message").value("Drive application is already closed"));
    }

    @Test
    @DisplayName("409 Conflict for duplicate application returns user-friendly applied message")
    void handleDataIntegrityViolation_Duplicate_409() throws Exception {
        mockMvc.perform(get("/test/duplicate-apply"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
            .andExpect(jsonPath("$.message").value("You have already applied to this drive"));
    }

    @Test
    @DisplayName("413 Payload Too Large returns resume size limit message")
    void handlePayloadTooLarge_413() throws Exception {
        mockMvc.perform(get("/test/payload-too-large"))
            .andExpect(status().isPayloadTooLarge())
            .andExpect(jsonPath("$.status").value(413))
            .andExpect(jsonPath("$.message").value("Your resume exceeds the maximum allowed file size."));
    }

    @Test
    @DisplayName("415 Unsupported Media Type returns PDF format requirement message")
    void handleUnsupportedMediaType_415() throws Exception {
        mockMvc.perform(get("/test/unsupported-media-type"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.status").value(415))
            .andExpect(jsonPath("$.message").value("This file format is not supported. Please upload a PDF file."));
    }

    @Test
    @DisplayName("500 Resume Upload failure returns user-friendly upload retry message")
    void handleResumeUploadException_500() throws Exception {
        mockMvc.perform(get("/test/resume-upload-error"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.status").value(500))
            .andExpect(jsonPath("$.message").value("We couldn't upload your resume right now. Please try again."));
    }

    @Test
    @DisplayName("500 Generic exception masks internal stack trace and returns safe message")
    void handleGenericException_MasksTechnicalDetails_500() throws Exception {
        mockMvc.perform(get("/test/generic-exception"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.status").value(500))
            .andExpect(jsonPath("$.message").value("Something went wrong on our side. Please try again later."));
    }
}

