package com.placementdesk.placementdesk_backend.companyDrive.service;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveReviewWorkItem;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveApplicationRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveDraftRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveReviewWorkItemRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundRepository;
import com.placementdesk.placementdesk_backend.companyDrive.repository.DriveRoundResultRepository;
import com.placementdesk.placementdesk_backend.identity.entity.Role;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResultReconciliationServiceTest {

    @Mock
    private DriveDraftRepository driveDraftRepository;

    @Mock
    private DriveRoundRepository driveRoundRepository;

    @Mock
    private DriveRoundResultRepository driveRoundResultRepository;

    @Mock
    private DriveApplicationRepository driveApplicationRepository;

    @Mock
    private DriveReviewWorkItemRepository driveReviewWorkItemRepository;

    @InjectMocks
    private ResultReconciliationService reconciliationService;

    private DriveDraft testDrive;
    private User testStudent;
    private DriveRound round1;
    private DriveRound round2;
    private DriveApplication testApp;

    @BeforeEach
    void setUp() {
        testDrive = new DriveDraft();
        testDrive.setId(10L);
        testDrive.setTitle("Tech Lead Campus Drive");

        Role studentRole = new Role();
        studentRole.setName("STUDENT");

        testStudent = new User();
        testStudent.setId(100L);
        testStudent.setEmail("candidate@test.com");
        testStudent.setRole(studentRole);

        round1 = new DriveRound(testDrive, 1, "Aptitude Round", "ONLINE_TEST", null, "PREREQUISITE_NONE");
        round1.setId(1L);
        round1.setResultsPublished(true);

        round2 = new DriveRound(testDrive, 2, "Technical Interview", "TECHNICAL_INTERVIEW", null, "PREREQUISITE_NONE");
        round2.setId(2L);
        round2.setResultsPublished(true);

        testApp = new DriveApplication();
        testApp.setId(50L);
        testApp.setDrive(testDrive);
        testApp.setStudent(testStudent);
        testApp.setStatus("SHORTLISTED");
    }

    @Test
    @DisplayName("T34: Reconcile detects candidate rejected in Round 1 who has recorded result in Round 2")
    void reconcileDrive_DetectsDownstreamDiscrepancy() {
        DriveRoundResult rejectedR1 = new DriveRoundResult(round1, testStudent, "REJECTED", "30", null, null);
        DriveRoundResult activeR2 = new DriveRoundResult(round2, testStudent, "QUALIFIED", "85", null, null);

        when(driveDraftRepository.findById(10L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(10L)).thenReturn(List.of(round1, round2));
        when(driveApplicationRepository.findByDrive_IdAndStatusNot(10L, "WITHDRAWN")).thenReturn(List.of(testApp));
        when(driveRoundResultRepository.findByRound_Id(1L)).thenReturn(List.of(rejectedR1));
        when(driveRoundResultRepository.findByRound_Id(2L)).thenReturn(List.of(activeR2));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(2L, 100L)).thenReturn(Optional.of(activeR2));
        when(driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
                10L, 100L, "DOWNSTREAM_DISCREPANCY", "REQUIRES_REVIEW"
        )).thenReturn(false);

        var report = reconciliationService.reconcileDrive(10L);

        assertThat(report.drivesScanned()).isEqualTo(1);
        assertThat(report.discrepanciesDetected()).isGreaterThanOrEqualTo(1);
        assertThat(report.newItemsFlagged()).isGreaterThanOrEqualTo(1);

        verify(driveReviewWorkItemRepository).save(argThat(item ->
                "DOWNSTREAM_DISCREPANCY".equals(item.getIssueType()) &&
                "REQUIRES_REVIEW".equals(item.getStatus())
        ));
    }

    @Test
    @DisplayName("T34: Reconciliation is repeat-safe and idempotent (does not duplicate review work items)")
    void reconcileDrive_Idempotent_DoesNotDuplicateReviewItems() {
        DriveRoundResult rejectedR1 = new DriveRoundResult(round1, testStudent, "REJECTED", "30", null, null);
        DriveRoundResult activeR2 = new DriveRoundResult(round2, testStudent, "QUALIFIED", "85", null, null);

        when(driveDraftRepository.findById(10L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(10L)).thenReturn(List.of(round1, round2));
        when(driveApplicationRepository.findByDrive_IdAndStatusNot(10L, "WITHDRAWN")).thenReturn(List.of(testApp));
        when(driveRoundResultRepository.findByRound_Id(1L)).thenReturn(List.of(rejectedR1));
        when(driveRoundResultRepository.findByRound_Id(2L)).thenReturn(List.of(activeR2));
        when(driveRoundResultRepository.findByRound_IdAndStudent_Id(2L, 100L)).thenReturn(Optional.of(activeR2));

        // Already flagged previously!
        when(driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
                10L, 100L, "DOWNSTREAM_DISCREPANCY", "REQUIRES_REVIEW"
        )).thenReturn(true);
        when(driveReviewWorkItemRepository.existsByDrive_IdAndStudent_IdAndIssueTypeAndStatus(
                10L, 100L, "STATUS_CONTRADICTION", "REQUIRES_REVIEW"
        )).thenReturn(true);

        var report = reconciliationService.reconcileDrive(10L);

        assertThat(report.newItemsFlagged()).isEqualTo(0);
        assertThat(report.alreadyFlaggedItems()).isGreaterThanOrEqualTo(1);
        verify(driveReviewWorkItemRepository, never()).save(any());
    }

    @Test
    @DisplayName("T34: Clean drives produce zero discrepancies and no modifications")
    void reconcileDrive_NoDiscrepancies_Safe() {
        DriveRoundResult qualifiedR1 = new DriveRoundResult(round1, testStudent, "QUALIFIED", "90", null, null);
        DriveRoundResult qualifiedR2 = new DriveRoundResult(round2, testStudent, "QUALIFIED", "85", null, null);

        when(driveDraftRepository.findById(10L)).thenReturn(Optional.of(testDrive));
        when(driveRoundRepository.findByDrive_IdOrderByRoundSequenceAsc(10L)).thenReturn(List.of(round1, round2));
        when(driveApplicationRepository.findByDrive_IdAndStatusNot(10L, "WITHDRAWN")).thenReturn(List.of(testApp));
        when(driveRoundResultRepository.findByRound_Id(1L)).thenReturn(List.of(qualifiedR1));
        when(driveRoundResultRepository.findByRound_Id(2L)).thenReturn(List.of(qualifiedR2));

        var report = reconciliationService.reconcileDrive(10L);

        assertThat(report.discrepanciesDetected()).isEqualTo(0);
        assertThat(report.newItemsFlagged()).isEqualTo(0);
        verify(driveReviewWorkItemRepository, never()).save(any());
    }
}
