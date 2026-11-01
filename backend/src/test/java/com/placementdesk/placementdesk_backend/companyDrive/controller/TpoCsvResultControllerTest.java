package com.placementdesk.placementdesk_backend.companyDrive.controller;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingBatchResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.CsvStagingRowResponse;
import com.placementdesk.placementdesk_backend.companyDrive.service.CsvResultStagingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class TpoCsvResultControllerTest {

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private CsvResultStagingService csvResultStagingService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("POST /upload succeeds with 201 Created and batch staging response for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void uploadCsv_SuccessForTpo() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file", "results.csv", "text/csv", "application_id,student_roll,status,note\n1001,21CS001,QUALIFIED,OK".getBytes()
        );

        CsvStagingRowResponse row = new CsvStagingRowResponse(
            1L, 1, 1001L, "21CS001", "QUALIFIED", "OK", true, null
        );

        CsvStagingBatchResponse response = new CsvStagingBatchResponse(
            50L, 10L, 1, "Online Test", "results.csv", 1, 1, 0, "VALIDATED", 0, LocalDateTime.now(), List.of(row)
        );

        when(csvResultStagingService.uploadAndStageCsv(eq(100L), eq(10L), any(), eq("tpo@test.com")))
            .thenReturn(response);

        mockMvc.perform(multipart("/api/tpo/drives/100/rounds/10/results/csv/upload")
                        .file(file)
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.batchId").value(50))
                .andExpect(jsonPath("$.totalRows").value(1))
                .andExpect(jsonPath("$.validRows").value(1))
                .andExpect(jsonPath("$.invalidRows").value(0))
                .andExpect(jsonPath("$.status").value("VALIDATED"))
                .andExpect(jsonPath("$.rows", hasSize(1)))
                .andExpect(jsonPath("$.rows[0].studentRoll").value("21CS001"));
    }

    @Test
    @DisplayName("GET /template returns 200 with text/csv attachment and exact headers")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void downloadTemplate_Success() throws Exception {
        String template = "application_id,student_roll,status,note\n1001,21CS001,QUALIFIED,Sample\n";
        when(csvResultStagingService.generateCsvTemplate(100L, 10L)).thenReturn(template);

        mockMvc.perform(get("/api/tpo/drives/100/rounds/10/results/csv/template"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment; filename=\"round-10-results-template.csv\"")))
                .andExpect(content().string(containsString("application_id,student_roll,status,note")));
    }

    @Test
    @DisplayName("POST /upload is forbidden (403) for STUDENT role")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void uploadCsv_ForbiddenForStudent() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file", "results.csv", "text/csv", "test".getBytes()
        );

        mockMvc.perform(multipart("/api/tpo/drives/100/rounds/10/results/csv/upload")
                        .file(file))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET /batches/{id} returns staging batch review details")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void getBatch_Success() throws Exception {
        CsvStagingBatchResponse response = new CsvStagingBatchResponse(
            50L, 10L, 1, "Online Test", "results.csv", 2, 1, 1, "STAGED", 0, LocalDateTime.now(), List.of()
        );

        when(csvResultStagingService.getStagingBatch(100L, 10L, 50L)).thenReturn(response);

        mockMvc.perform(get("/api/tpo/drives/100/rounds/10/results/csv/batches/50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batchId").value(50))
                .andExpect(jsonPath("$.status").value("STAGED"))
                .andExpect(jsonPath("$.invalidRows").value(1));
    }

    @Test
    @DisplayName("GET /batches/{id}/errors/csv returns error CSV with text/csv attachment for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void downloadErrorReport_SuccessForTpo() throws Exception {
        String errorCsv = "row_index,application_id,student_roll,status,note,error_message\n2,,21CS002,INVALID,,Invalid status\n";
        when(csvResultStagingService.exportErrorRowsCsv(100L, 10L, 50L)).thenReturn(errorCsv);

        mockMvc.perform(get("/api/tpo/drives/100/rounds/10/results/csv/batches/50/errors/csv"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("batch-50-errors.csv")))
                .andExpect(content().string(containsString("row_index,application_id,student_roll")))
                .andExpect(content().string(containsString("Invalid status")));
    }

    @Test
    @DisplayName("GET /batches/{id}/errors/csv is forbidden (403) for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void downloadErrorReport_ForbiddenForStudent() throws Exception {
        mockMvc.perform(get("/api/tpo/drives/100/rounds/10/results/csv/batches/50/errors/csv"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("POST /batches/{id}/publish publishes READY batch for TPO")
    @WithMockUser(username = "tpo@test.com", roles = "TPO")
    void publishBatch_SuccessForTpo() throws Exception {
        CsvStagingBatchResponse published = new CsvStagingBatchResponse(
            50L, 10L, 1, "Online Test", "results.csv", 2, 2, 0, "PUBLISHED", 1, LocalDateTime.now(), List.of()
        );

        when(csvResultStagingService.publishStagedResults(eq(100L), eq(10L), eq(50L), any(), eq("tpo@test.com")))
            .thenReturn(published);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/tpo/drives/100/rounds/10/results/csv/batches/50/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchVersion\":0,\"roundVersion\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.validRows").value(2));
    }

    @Test
    @DisplayName("POST /batches/{id}/publish is forbidden (403) for STUDENT")
    @WithMockUser(username = "student@test.com", roles = "STUDENT")
    void publishBatch_ForbiddenForStudent() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/tpo/drives/100/rounds/10/results/csv/batches/50/publish")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"batchVersion\":0}"))
                .andExpect(status().isForbidden());
    }
}
