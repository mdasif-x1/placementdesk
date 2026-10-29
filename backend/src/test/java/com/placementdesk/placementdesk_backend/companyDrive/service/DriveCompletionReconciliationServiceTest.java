package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.dto.CompleteDriveRequest;
import com.placementdesk.placementdesk_backend.companyDrive.dto.DriveCompletionReadinessResponse;
import com.placementdesk.placementdesk_backend.companyDrive.entity.Company;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveLifecycleAuditLog;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveLifecycleAuditLogRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveReviewWorkItemRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import com.placementdesk.placementdesk_backend.offer.repository.PlacementOfferRepository;
import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import com.placementdesk.placementdesk_backend.scheduling.repository.InterviewSessionRepository;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("T48: Cross-Module Drive Completion Reconciliation Tests")
class DriveCompletionReconciliationServiceTest {

    @Mock
    private DriveDraftRepository driveRepository;

    @Mock
    private DriveRoundRepository roundRepository;

    @Mock
    private DriveRoundResultRepository resultRepository;

    @Mock
    private DriveReviewWorkItemRepository reviewWorkItemRepository;

    @Mock
    private DriveApplicationRepository applicationRepository;

    @Mock
    private InterviewSessionRepository sessionRepository;

    @Mock
    private PlacementOfferRepository offerRepository;

    @Mock
    private DriveLifecycleAuditLogRepository auditLogRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private DriveCompletionReconciliationService reconciliationService;

    private DriveDraft drive;
    private User tpoUser;
    private DriveRound completedRound;

    @BeforeEach
    void setUp() {
        Company company = new Company();
        company.setId(10L);
        company.setName("Acme Innovations");

        drive = new DriveDraft();
        drive.setId(100L);
        drive.setTitle("Graduate Trainee 2026");
        drive.setCompany(company);
        drive.setStatus("PUBLISHED");

        Role role = new Role();
        role.setName("ROLE_TPO");
        tpoUser = new User();
        tpoUser.setId(1L);
        tpoUser.setEmail("tpo@college.edu");
        tpoUser.setRole(role);

        completedRound = new DriveRound();
        completedRound.setId(201L);
        completedRound.setDrive(drive);
        completedRound.setRoundSequence(1);
        completedRound.setName("Technical Assessment");
        completedRound.setStatus("COMPLETED");
        completedRound.setResultsPublished(true);

        lenient().when(userRepository.findByEmail(anyString())).thenReturn(Optional.of(tpoUser));
    }

    @Test
    @DisplayName("T48: Readiness check reports blocking item when rounds are not completed")
    void checkReadiness_ReportsBlockingItem_WhenRoundsNotCompleted() {
        completedRound.setStatus("PUBLISHED"); // Not COMPLETED

        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(Collections.emptyList());
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        DriveCompletionReadinessResponse response = reconciliationService.checkReadiness(100L);

        assertNotNull(response);
        assertFalse(response.canComplete());
        assertTrue(response.blockingIssuesCount() >= 1);
        assertTrue(response.items().stream().anyMatch(i -> i.status().equals("BLOCKING") && i.category().equals("ROUNDS")));
    }

    @Test
    @DisplayName("T48: Readiness check reports blocking item when candidate evaluation results are pending")
    void checkReadiness_ReportsBlockingItem_WhenResultsPending() {
        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(3L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(Collections.emptyList());
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        DriveCompletionReadinessResponse response = reconciliationService.checkReadiness(100L);

        assertFalse(response.canComplete());
        assertTrue(response.items().stream().anyMatch(i -> i.status().equals("BLOCKING") && i.category().equals("RESULTS")));
    }

    @Test
    @DisplayName("T48: Readiness check reports blocking item when unresolved review work items exist")
    void checkReadiness_ReportsBlockingItem_WhenReviewWorkItemsExist() {
        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(2L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(Collections.emptyList());
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        DriveCompletionReadinessResponse response = reconciliationService.checkReadiness(100L);

        assertFalse(response.canComplete());
        assertTrue(response.items().stream().anyMatch(i -> i.status().equals("BLOCKING") && i.category().equals("RESULTS")));
    }

    @Test
    @DisplayName("T48: Readiness check reports blocking item when active interview sessions exist")
    void checkReadiness_ReportsBlockingItem_WhenActiveSessionsExist() {
        InterviewSession activeSession = new InterviewSession();
        activeSession.setId(301L);
        activeSession.setState(InterviewSession.STATE_IN_PROGRESS);

        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(List.of(activeSession));
        when(offerRepository.findByDrive_Id(100L)).thenReturn(Collections.emptyList());
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        DriveCompletionReadinessResponse response = reconciliationService.checkReadiness(100L);

        assertFalse(response.canComplete());
        assertTrue(response.items().stream().anyMatch(i -> i.status().equals("BLOCKING") && i.category().equals("SCHEDULES")));
    }

    @Test
    @DisplayName("T48: Readiness check reports blocking item when active unexpired offers are awaiting candidate response")
    void checkReadiness_ReportsBlockingItem_WhenActiveOffersExist() {
        PlacementOffer unexpiredOffer = new PlacementOffer();
        unexpiredOffer.setId(401L);
        unexpiredOffer.setStudent(tpoUser);
        unexpiredOffer.setStatus("ISSUED");
        unexpiredOffer.setExpiresAt(LocalDateTime.now().plusDays(3));

        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(List.of(unexpiredOffer));
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        DriveCompletionReadinessResponse response = reconciliationService.checkReadiness(100L);

        assertFalse(response.canComplete());
        assertTrue(response.items().stream().anyMatch(i -> i.status().equals("BLOCKING") && i.category().equals("OFFERS")));
    }

    @Test
    @DisplayName("T48: Readiness passes (canComplete=true) when all rounds completed, zero pending results, zero active sessions, all offers resolved")
    void checkReadiness_CanCompleteTrue_WhenAllConditionsSatisfied() {
        PlacementOffer acceptedOffer = new PlacementOffer();
        acceptedOffer.setId(401L);
        acceptedOffer.setStatus("ACCEPTED");
        acceptedOffer.setExpiresAt(LocalDateTime.now().plusDays(3));

        PlacementOffer withdrawnOffer = new PlacementOffer();
        withdrawnOffer.setId(402L);
        withdrawnOffer.setStatus("WITHDRAWN");
        withdrawnOffer.setExpiresAt(LocalDateTime.now().plusDays(3));

        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(List.of(acceptedOffer, withdrawnOffer));
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        DriveCompletionReadinessResponse response = reconciliationService.checkReadiness(100L);

        assertTrue(response.canComplete());
        assertEquals(0, response.blockingIssuesCount());
    }

    @Test
    @DisplayName("T48: completeDrive throws IllegalStateException when drive is not ready for completion")
    void completeDrive_ThrowsException_WhenBlockingItemsExist() {
        completedRound.setStatus("PUBLISHED"); // Not completed

        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(Collections.emptyList());
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);

        CompleteDriveRequest request = new CompleteDriveRequest("Drive wrapped up", false);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            reconciliationService.completeDrive(100L, request, "tpo@college.edu")
        );
        assertTrue(ex.getMessage().contains("Cannot complete drive"));
        verify(driveRepository, never()).save(any());
        verify(auditLogRepository, never()).save(any());
    }

    @Test
    @DisplayName("T48: completeDrive successfully transitions drive to COMPLETED and creates audit log")
    void completeDrive_Success_WhenReady() {
        PlacementOffer acceptedOffer = new PlacementOffer();
        acceptedOffer.setId(401L);
        acceptedOffer.setStatus("ACCEPTED");
        acceptedOffer.setExpiresAt(LocalDateTime.now().plusDays(3));

        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(List.of(acceptedOffer));
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpoUser));
        when(driveRepository.save(any(DriveDraft.class))).thenAnswer(i -> i.getArgument(0));

        CompleteDriveRequest request = new CompleteDriveRequest("All selections confirmed and wrapped", false);

        reconciliationService.completeDrive(100L, request, "tpo@college.edu");

        assertEquals("COMPLETED", drive.getStatus());
        verify(driveRepository).save(drive);

        ArgumentCaptor<DriveLifecycleAuditLog> logCaptor = ArgumentCaptor.forClass(DriveLifecycleAuditLog.class);
        verify(auditLogRepository).save(logCaptor.capture());
        DriveLifecycleAuditLog savedLog = logCaptor.getValue();
        assertEquals("COMPLETED", savedLog.getToStatus());
        assertEquals("COMPLETED", savedLog.getEventType());
        assertEquals("All selections confirmed and wrapped", savedLog.getReason());
    }

    @Test
    @DisplayName("T48: completeDrive is idempotent if drive is already COMPLETED")
    void completeDrive_Idempotent_WhenAlreadyCompleted() {
        drive.setStatus("COMPLETED");
        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));

        CompleteDriveRequest request = new CompleteDriveRequest("Repeated completion call", false);

        assertDoesNotThrow(() ->
            reconciliationService.completeDrive(100L, request, "tpo@college.edu")
        );
        verify(driveRepository, never()).save(any());
    }

    @Test
    @DisplayName("T48 Critical Invariant: Drive round results are NEVER mutated during readiness check or completion")
    void criticalInvariant_DriveRoundResultsUntouched() {
        when(driveRepository.findById(100L)).thenReturn(Optional.of(drive));
        when(roundRepository.findByDrive_IdOrderByRoundSequenceAsc(100L)).thenReturn(List.of(completedRound));
        when(resultRepository.countByRound_Drive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(reviewWorkItemRepository.countByDrive_IdAndStatus(100L, "PENDING")).thenReturn(0L);
        when(sessionRepository.findActiveSessionsByDriveId(100L)).thenReturn(Collections.emptyList());
        when(offerRepository.findByDrive_Id(100L)).thenReturn(Collections.emptyList());
        when(resultRepository.findByRound_IdAndStatus(201L, "QUALIFIED")).thenReturn(Collections.emptyList());
        when(applicationRepository.countByDrive_Id(100L)).thenReturn(10L);
        when(userRepository.findByEmail("tpo@college.edu")).thenReturn(Optional.of(tpoUser));

        reconciliationService.checkReadiness(100L);
        reconciliationService.completeDrive(100L, new CompleteDriveRequest("Wrap up", false), "tpo@college.edu");

        // Zero mutation on results
        verify(resultRepository, never()).save(any());
        verify(resultRepository, never()).saveAll(any());
        verify(resultRepository, never()).delete(any());
    }
}
