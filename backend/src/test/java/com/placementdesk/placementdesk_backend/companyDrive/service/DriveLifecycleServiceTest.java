package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveDeadlineExtensionRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveLifecycleRequest;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveLifecycleAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveCriteriaSnapshotRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveLifecycleAuditLogRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DriveLifecycleServiceTest {

    @Mock
    private DriveDraftRepository driveDraftRepository;

    @Mock
    private DriveCriteriaSnapshotRepository criteriaSnapshotRepository;

    @Mock
    private DriveLifecycleAuditLogRepository auditLogRepository;

    @Mock
    private UserRepository userRepository;

    private DriveLifecycleService service;
    private DriveDraft drive;
    private User actor;

    @BeforeEach
    void setUp() {
        service = new DriveLifecycleService(
            driveDraftRepository,
            criteriaSnapshotRepository,
            auditLogRepository,
            userRepository
        );

        Company company = new Company();
        company.setId(10L);
        company.setName("Example Company");

        drive = new DriveDraft();
        drive.setId(1L);
        drive.setCompany(company);
        drive.setTitle("Java Backend Intern");
        drive.setRole("Backend Intern");
        drive.setEligibleBatch("2027");
        drive.setEligibleBranches("CSE");
        drive.setMinimumCgpa(new BigDecimal("7.00"));
        drive.setMaximumBacklogs(0);
        drive.setApplicationDeadline(LocalDateTime.now().plusDays(10));
        drive.setStatus("DRAFT");

        actor = new User();
        actor.setId(2L);
        actor.setEmail("tpo@example.com");
    }

    @Test
    void publishShouldCreateFirstCriteriaSnapshotAndAudit() {
        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));

        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(actor));

        when(criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(1L))
            .thenReturn(Optional.empty());

        when(driveDraftRepository.save(drive))
            .thenReturn(drive);

        var response = service.publishDrive(1L, "tpo@example.com");

        assertEquals("PUBLISHED", response.status());

        ArgumentCaptor<DriveCriteriaSnapshot> snapshotCaptor =
            ArgumentCaptor.forClass(DriveCriteriaSnapshot.class);

        verify(criteriaSnapshotRepository).save(snapshotCaptor.capture());

        assertEquals(1, snapshotCaptor.getValue().getCriteriaVersion());
        assertEquals("2027", snapshotCaptor.getValue().getEligibleBatch());
        assertEquals(actor, snapshotCaptor.getValue().getPublishedBy());

        ArgumentCaptor<DriveLifecycleAuditLog> auditCaptor =
            ArgumentCaptor.forClass(DriveLifecycleAuditLog.class);

        verify(auditLogRepository).save(auditCaptor.capture());

        assertEquals("PUBLISHED", auditCaptor.getValue().getEventType());
        assertEquals("DRAFT", auditCaptor.getValue().getFromStatus());
        assertEquals("PUBLISHED", auditCaptor.getValue().getToStatus());
    }

    @Test
    void publishShouldRejectDriveWithoutEligibleBatch() {
        drive.setEligibleBatch(null);

        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));

        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(actor));

        assertThrows(
            IllegalArgumentException.class,
            () -> service.publishDrive(1L, "tpo@example.com")
        );

        verify(criteriaSnapshotRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void publishShouldRejectAlreadyPublishedDrive() {
        drive.setStatus("PUBLISHED");

        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));

        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(actor));

        assertThrows(
            IllegalStateException.class,
            () -> service.publishDrive(1L, "tpo@example.com")
        );

        verify(criteriaSnapshotRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void closeShouldRejectMissingReason() {
        assertThrows(
            IllegalArgumentException.class,
            () -> service.closeDrive(
                1L,
                new DriveLifecycleRequest(" "),
                "tpo@example.com"
            )
        );

        verify(driveDraftRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void cancelShouldRejectMissingReason() {
        assertThrows(
            IllegalArgumentException.class,
            () -> service.cancelDrive(
                1L,
                new DriveLifecycleRequest(null),
                "tpo@example.com"
            )
        );

        verify(driveDraftRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void deadlineExtensionShouldCreateNextSnapshotAndAudit() {
        drive.setStatus("PUBLISHED");

        DriveCriteriaSnapshot previousSnapshot = new DriveCriteriaSnapshot(
            drive,
            1,
            drive.getEligibleBatch(),
            drive.getEligibleBranches(),
            drive.getMinimumCgpa(),
            drive.getMaximumBacklogs(),
            drive.getApplicationDeadline(),
            actor
        );

        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));

        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(actor));

        when(criteriaSnapshotRepository
            .findTopByDrive_IdOrderByCriteriaVersionDesc(1L))
            .thenReturn(Optional.of(previousSnapshot));

        when(driveDraftRepository.save(drive))
            .thenReturn(drive);

        LocalDateTime newDeadline =
            drive.getApplicationDeadline().plusDays(5);

        var response = service.extendDeadline(
            1L,
            new DriveDeadlineExtensionRequest(
                newDeadline,
                "More time for applications"
            ),
            "tpo@example.com"
        );

        assertEquals("PUBLISHED", response.status());

        ArgumentCaptor<DriveCriteriaSnapshot> snapshotCaptor =
            ArgumentCaptor.forClass(DriveCriteriaSnapshot.class);

        verify(criteriaSnapshotRepository).save(snapshotCaptor.capture());

        assertEquals(2, snapshotCaptor.getValue().getCriteriaVersion());
        assertEquals(
            newDeadline,
            snapshotCaptor.getValue().getApplicationDeadline()
        );
        assertEquals(actor, snapshotCaptor.getValue().getPublishedBy());

        ArgumentCaptor<DriveLifecycleAuditLog> auditCaptor =
            ArgumentCaptor.forClass(DriveLifecycleAuditLog.class);

        verify(auditLogRepository).save(auditCaptor.capture());

        assertEquals(
            "DEADLINE_EXTENDED",
            auditCaptor.getValue().getEventType()
        );
    }

    @Test
    void deadlineExtensionShouldRejectEarlierDeadline() {
        drive.setStatus("PUBLISHED");

        LocalDateTime oldDeadline = drive.getApplicationDeadline();

        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));

        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(actor));

        assertThrows(
            IllegalArgumentException.class,
            () -> service.extendDeadline(
                1L,
                new DriveDeadlineExtensionRequest(
                    oldDeadline.minusDays(1),
                    "Incorrect deadline"
                ),
                "tpo@example.com"
            )
        );

        verify(criteriaSnapshotRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    void deadlineExtensionShouldRejectDraftDrive() {
        when(driveDraftRepository.findById(1L))
            .thenReturn(Optional.of(drive));

        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(actor));

        assertThrows(
            IllegalStateException.class,
            () -> service.extendDeadline(
                1L,
                new DriveDeadlineExtensionRequest(
                    LocalDateTime.now().plusDays(20),
                    "Deadline update"
                ),
                "tpo@example.com"
            )
        );

        verify(criteriaSnapshotRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }
}
