package com.placementdesk.placementdesk_backend.academicVerification.service;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionSubmissionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.VerifiedAcademicSnapshot;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicCorrectionRequestRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.VerifiedAcademicSnapshotRepository;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcademicCorrectionServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AcademicRecordRepository academicRecordRepository;

    @Mock
    private AcademicCorrectionRequestRepository correctionRequestRepository;

    @Mock
    private VerifiedAcademicSnapshotRepository snapshotRepository;

    private AcademicCorrectionService correctionService;

    @BeforeEach
    void setUp() {
        correctionService = new AcademicCorrectionService(
            userRepository,
            academicRecordRepository,
            correctionRequestRepository,
            snapshotRepository
        );
    }

    @Test
    void requestCorrectionShouldFailIfRecordIsNotVerified() {
        AcademicRecord record = new AcademicRecord();
        record.setId(50L);
        record.setStatus(AcademicVerificationStatus.PENDING_VERIFICATION);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(new User()));
        when(academicRecordRepository.findByStudentProfile_User_Email("student@example.com"))
            .thenReturn(Optional.of(record));

        AcademicCorrectionSubmissionRequest request = createSubmissionRequest();

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> correctionService.requestCorrection("student@example.com", request)
        );

        assertEquals("Only verified academic records can have correction requests", ex.getMessage());
        verify(correctionRequestRepository, never()).save(any());
    }

    @Test
    void requestCorrectionShouldFailIfCorrectionAlreadyPending() {
        AcademicRecord record = new AcademicRecord();
        record.setId(50L);
        record.setStatus(AcademicVerificationStatus.VERIFIED);

        when(userRepository.findByEmail("student@example.com")).thenReturn(Optional.of(new User()));
        when(academicRecordRepository.findByStudentProfile_User_Email("student@example.com"))
            .thenReturn(Optional.of(record));
        when(correctionRequestRepository.existsByAcademicRecord_IdAndStatus(50L, AcademicCorrectionStatus.PENDING))
            .thenReturn(true);

        AcademicCorrectionSubmissionRequest request = createSubmissionRequest();

        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> correctionService.requestCorrection("student@example.com", request)
        );

        assertEquals("A correction request is already awaiting TPO review", ex.getMessage());
        verify(correctionRequestRepository, never()).save(any());
    }

    @Test
    void approveShouldAtomicallyIncrementVersionSaveSnapshotAndMarkApproved() {
        AcademicRecord record = new AcademicRecord();
        record.setId(50L);
        record.setSubmissionVersion(1L);
        record.setStatus(AcademicVerificationStatus.VERIFIED);
        record.setCgpa(new BigDecimal("7.50"));

        AcademicCorrectionRequest correction = new AcademicCorrectionRequest();
        correction.setId(10L);
        correction.setAcademicRecord(record);
        correction.setStatus(AcademicCorrectionStatus.PENDING);
        correction.setProposedTenthPercentage(new BigDecimal("90.00"));
        correction.setProposedTwelfthPercentage(new BigDecimal("92.00"));
        correction.setProposedCgpa(new BigDecimal("8.80"));
        correction.setProposedBacklogCount(0);
        correction.setProposedGapYears(0);
        correction.setBaseSubmissionVersion(1L);
        correction.setLockVersion(0L);

        User reviewer = new User();
        reviewer.setEmail("tpo@example.com");

        when(correctionRequestRepository.findById(10L)).thenReturn(Optional.of(correction));
        when(userRepository.findByEmail("tpo@example.com")).thenReturn(Optional.of(reviewer));
        when(academicRecordRepository.save(record)).thenReturn(record);
        when(correctionRequestRepository.save(correction)).thenReturn(correction);

        AcademicCorrectionResponse response = correctionService.approve(10L, 0L, "tpo@example.com");

        assertEquals(2L, record.getSubmissionVersion());
        assertEquals(new BigDecimal("8.80"), record.getCgpa());
        assertEquals(AcademicVerificationStatus.VERIFIED, record.getStatus());
        assertEquals(reviewer, record.getReviewedBy());
        assertNotNull(record.getReviewedAt());

        verify(academicRecordRepository).save(record);

        ArgumentCaptor<VerifiedAcademicSnapshot> snapshotCaptor =
            ArgumentCaptor.forClass(VerifiedAcademicSnapshot.class);
        verify(snapshotRepository).save(snapshotCaptor.capture());
        assertEquals(2L, snapshotCaptor.getValue().getSubmissionVersion());

        assertEquals(AcademicCorrectionStatus.APPROVED, correction.getStatus());
        assertEquals(reviewer, correction.getReviewedBy());
        assertNull(correction.getDecisionReason());
    }

    @Test
    void rejectShouldPreserveRecordAndSnapshotWhileMarkingCorrectionRejected() {
        AcademicRecord record = new AcademicRecord();
        record.setId(50L);
        record.setSubmissionVersion(1L);
        record.setStatus(AcademicVerificationStatus.VERIFIED);
        record.setCgpa(new BigDecimal("7.50"));

        AcademicCorrectionRequest correction = new AcademicCorrectionRequest();
        correction.setId(10L);
        correction.setAcademicRecord(record);
        correction.setStatus(AcademicCorrectionStatus.PENDING);
        correction.setProposedCgpa(new BigDecimal("9.50"));
        correction.setBaseSubmissionVersion(1L);
        correction.setLockVersion(0L);

        User reviewer = new User();
        reviewer.setEmail("tpo@example.com");

        when(correctionRequestRepository.findById(10L)).thenReturn(Optional.of(correction));
        when(userRepository.findByEmail("tpo@example.com")).thenReturn(Optional.of(reviewer));
        when(correctionRequestRepository.save(correction)).thenReturn(correction);

        AcademicCorrectionResponse response = correctionService.reject(
            10L,
            0L,
            "tpo@example.com",
            "Grade card does not support the claimed CGPA"
        );

        // Academic record must NOT be changed or saved
        assertEquals(1L, record.getSubmissionVersion());
        assertEquals(new BigDecimal("7.50"), record.getCgpa());
        verify(academicRecordRepository, never()).save(any());
        verify(snapshotRepository, never()).save(any());

        assertEquals(AcademicCorrectionStatus.REJECTED, correction.getStatus());
        assertEquals("Grade card does not support the claimed CGPA", correction.getDecisionReason());
        assertEquals(reviewer, correction.getReviewedBy());
    }

    private AcademicCorrectionSubmissionRequest createSubmissionRequest() {
        return new AcademicCorrectionSubmissionRequest(
            new BigDecimal("90.00"),
            new BigDecimal("92.00"),
            null,
            new BigDecimal("8.80"),
            0,
            0,
            "Updated with semester 6 grade card"
        );
    }
}
