package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftResponse;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDraftSaveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.CompanyRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriveDraftServiceTest {

    @Mock
    private DriveDraftRepository driveDraftRepository;

    @Mock
    private CompanyRepository companyRepository;

    private DriveDraftService draftService;

    @BeforeEach
    void setUp() {
        draftService = new DriveDraftService(driveDraftRepository, companyRepository);
    }

    @Test
    void createDraftShouldSaveValidDraftWithNewlineSeparatedBranches() {
        Company company = new Company();
        company.setId(10L);
        company.setName("Acme Corp");

        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));
        when(driveDraftRepository.save(any(DriveDraft.class))).thenAnswer(invocation -> {
            DriveDraft draft = invocation.getArgument(0);
            draft.setId(100L);
            return draft;
        });

        DriveDraftSaveRequest request = new DriveDraftSaveRequest(
            10L,
            "Software Engineer Drive",
            "SDE-1",
            "Bangalore",
            new BigDecimal("12.50"),
            "2026",
            List.of("CSE", "IT"),
            new BigDecimal("7.50"),
            1,
            LocalDateTime.now().plusDays(10),
            "Clean plain-text role description.",
            "https://acme.example.com/job-spec.pdf"
        );

        DriveDraftResponse response = draftService.createDraft(request);

        assertNotNull(response);
        assertEquals(100L, response.id());
        assertEquals("DRAFT", response.status());

        ArgumentCaptor<DriveDraft> captor = ArgumentCaptor.forClass(DriveDraft.class);
        verify(driveDraftRepository).save(captor.capture());
        DriveDraft saved = captor.getValue();
        assertEquals("CSE\nIT", saved.getEligibleBranches());
        assertEquals("DRAFT", saved.getStatus());
        assertEquals(company, saved.getCompany());
    }

    @Test
    void createDraftShouldRejectPastDeadline() {
        DriveDraftSaveRequest request = new DriveDraftSaveRequest(
            10L,
            "Role",
            "Role",
            "Location",
            new BigDecimal("10.00"),
            "2026",
            List.of("CSE"),
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().minusDays(1),
            "Description",
            null
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> draftService.createDraft(request)
        );

        assertEquals("Application deadline must be in the future", ex.getMessage());
        verify(driveDraftRepository, never()).save(any());
    }

    @Test
    void createDraftShouldRejectHtmlInDescription() {
        Company company = new Company();
        company.setId(10L);
        when(companyRepository.findById(10L)).thenReturn(Optional.of(company));

        DriveDraftSaveRequest request = new DriveDraftSaveRequest(
            10L,
            "Role",
            "Role",
            "Location",
            new BigDecimal("10.00"),
            "2026",
            List.of("CSE"),
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().plusDays(5),
            "<p>This has HTML tags</p>",
            null
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> draftService.createDraft(request)
        );

        assertEquals("Description must be plain text; HTML tags are not allowed", ex.getMessage());
        verify(driveDraftRepository, never()).save(any());
    }

    @Test
    void createDraftShouldRejectInvalidAttachmentUrl() {
        DriveDraftSaveRequest request = new DriveDraftSaveRequest(
            10L,
            "Role",
            "Role",
            "Location",
            new BigDecimal("10.00"),
            "2026",
            List.of("CSE"),
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().plusDays(5),
            "Plain text description",
            "ftp://invalid.example.com/file.pdf"
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> draftService.createDraft(request)
        );

        assertEquals("Attachment URL must be a valid HTTP or HTTPS URL", ex.getMessage());
        verify(driveDraftRepository, never()).save(any());
    }

    @Test
    void createDraftShouldRejectNegativePackage() {
        DriveDraftSaveRequest request = new DriveDraftSaveRequest(
            10L,
            "Role",
            "Role",
            "Location",
            new BigDecimal("-5.00"),
            "2026",
            List.of("CSE"),
            new BigDecimal("7.00"),
            0,
            LocalDateTime.now().plusDays(5),
            "Plain text description",
            null
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> draftService.createDraft(request)
        );

        assertEquals("Package amount cannot be negative", ex.getMessage());
        verify(driveDraftRepository, never()).save(any());
    }

    @Test
    void createDraftShouldRejectInvalidCgpa() {
        DriveDraftSaveRequest request = new DriveDraftSaveRequest(
            10L,
            "Role",
            "Role",
            "Location",
            new BigDecimal("10.00"),
            "2026",
            List.of("CSE"),
            new BigDecimal("10.50"),
            0,
            LocalDateTime.now().plusDays(5),
            "Plain text description",
            null
        );

        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> draftService.createDraft(request)
        );

        assertEquals("Minimum CGPA must be between 0 and 10", ex.getMessage());
        verify(driveDraftRepository, never()).save(any());
    }
}
