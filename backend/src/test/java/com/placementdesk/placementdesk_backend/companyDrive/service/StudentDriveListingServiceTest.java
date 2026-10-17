package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.StudentDriveResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StudentDriveListingServiceTest {

    @Mock
    private DriveDraftRepository driveDraftRepository;
    @Mock
    private DriveCriteriaSnapshotRepository snapshotRepository;

    private StudentDriveListingService service;
    private Company company;
    private DriveDraft drive;
    private DriveCriteriaSnapshot snapshot;

    @BeforeEach
    void setUp() {
        service = new StudentDriveListingService(driveDraftRepository, snapshotRepository);

        company = new Company();
        company.setId(10L);
        company.setName("Acme Technologies");

        drive = new DriveDraft();
        drive.setId(100L);
        drive.setCompany(company);
        drive.setTitle("Graduate Trainee");
        drive.setRole("Backend Developer");
        drive.setLocation("Bangalore");
        drive.setPackageLpa(new BigDecimal("12.5"));
        drive.setStatus("PUBLISHED");

        User publisher = new User();
        publisher.setId(1L);

        snapshot = new DriveCriteriaSnapshot(
            drive,
            1,
            "2027",
            "CSE\nIT",
            new BigDecimal("7.50"),
            0,
            LocalDateTime.now().plusDays(7),
            publisher
        );
    }

    @Test
    void findAvailableDrivesShouldReturnMappedStudentResponses() {
        Page<DriveDraft> drivePage = new PageImpl<>(List.of(drive), PageRequest.of(0, 10), 1);

        when(driveDraftRepository.findStudentVisibleDrives(
            eq("PUBLISHED"),
            eq("Acme"),
            eq("CSE"),
            eq("2027"),
            any(Pageable.class)
        )).thenReturn(drivePage);

        when(snapshotRepository.findTopByDrive_IdOrderByCriteriaVersionDesc(100L))
            .thenReturn(Optional.of(snapshot));

        Page<StudentDriveResponse> result = service.findAvailableDrives(
            "Acme",
            "CSE",
            "2027",
            "PUBLISHED",
            0,
            10
        );

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());

        StudentDriveResponse item = result.getContent().get(0);
        assertEquals(100L, item.driveId());
        assertEquals("Acme Technologies", item.companyName());
        assertEquals("Graduate Trainee", item.title());
        assertEquals("Backend Developer", item.role());
        assertEquals("Bangalore", item.location());
        assertEquals(new BigDecimal("12.5"), item.packageLpa());
        assertEquals("PUBLISHED", item.status());
        assertEquals("2027", item.eligibleBatch());
        assertEquals("CSE\nIT", item.eligibleBranches());
        assertEquals(new BigDecimal("7.50"), item.minimumCgpa());
        assertEquals(0, item.maximumBacklogs());
        assertEquals(1, item.criteriaVersion());
    }

    @Test
    void findAvailableDrivesShouldNormalizeTrimmedAndBlankFilters() {
        Page<DriveDraft> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);

        when(driveDraftRepository.findStudentVisibleDrives(
            eq(null),
            eq(null),
            eq(null),
            eq(null),
            any(Pageable.class)
        )).thenReturn(emptyPage);

        Page<StudentDriveResponse> result = service.findAvailableDrives(
            "   ",
            "",
            null,
            "   ",
            0,
            10
        );

        assertNotNull(result);
        assertEquals(0, result.getTotalElements());
        verify(driveDraftRepository).findStudentVisibleDrives(
            eq(null),
            eq(null),
            eq(null),
            eq(null),
            any(Pageable.class)
        );
    }

    @Test
    void findAvailableDrivesShouldRejectNegativePageOrInvalidSize() {
        IllegalArgumentException ex1 = assertThrows(
            IllegalArgumentException.class,
            () -> service.findAvailableDrives(null, null, null, null, -1, 10)
        );
        assertEquals("Page number cannot be negative", ex1.getMessage());

        IllegalArgumentException ex2 = assertThrows(
            IllegalArgumentException.class,
            () -> service.findAvailableDrives(null, null, null, null, 0, 0)
        );
        assertEquals("Page size must be between 1 and 50", ex2.getMessage());

        IllegalArgumentException ex3 = assertThrows(
            IllegalArgumentException.class,
            () -> service.findAvailableDrives(null, null, null, null, 0, 51)
        );
        assertEquals("Page size must be between 1 and 50", ex3.getMessage());
    }

    @Test
    void findAvailableDrivesShouldRejectUnsupportedStatus() {
        IllegalArgumentException ex = assertThrows(
            IllegalArgumentException.class,
            () -> service.findAvailableDrives(null, null, null, "UNKNOWN_STATUS", 0, 10)
        );
        assertEquals("Unsupported drive status", ex.getMessage());
    }
}
