package com.placementdesk.placementdesk_backend.academicVerification.service;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.VerifiedAcademicSnapshot;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.VerifiedAcademicSnapshotRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AcademicVerificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private StudentProfileRepository studentProfileRepository;

    @Mock
    private AcademicRecordRepository academicRecordRepository;

    @Mock
    private VerifiedAcademicSnapshotRepository snapshotRepository;

    private AcademicVerificationService academicService;

    @BeforeEach
    void setUp() {
        academicService = new AcademicVerificationService(
            userRepository,
            studentProfileRepository,
            academicRecordRepository,
            snapshotRepository
        );
    }

    @Test
    void approveShouldCreateSnapshotForPendingSubmission() {
        AcademicRecord record = pendingRecord();
        User reviewer = new User();

        when(academicRecordRepository.findById(42L))
            .thenReturn(Optional.of(record));
        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(reviewer));
        when(academicRecordRepository.save(record)).thenReturn(record);

        academicService.approve(42L, 3L, "tpo@example.com");

        assertEquals(AcademicVerificationStatus.VERIFIED, record.getStatus());
        assertEquals(reviewer, record.getReviewedBy());
        assertNotNull(record.getReviewedAt());
        verify(snapshotRepository).save(any(VerifiedAcademicSnapshot.class));
    }

    @Test
    void rejectShouldSaveReasonAndNotCreateSnapshot() {
        AcademicRecord record = pendingRecord();
        User reviewer = new User();

        when(academicRecordRepository.findById(42L))
            .thenReturn(Optional.of(record));
        when(userRepository.findByEmail("tpo@example.com"))
            .thenReturn(Optional.of(reviewer));
        when(academicRecordRepository.save(record)).thenReturn(record);

        academicService.reject(
            42L,
            3L,
            "tpo@example.com",
            "Please correct the submitted CGPA"
        );

        assertEquals(AcademicVerificationStatus.REJECTED, record.getStatus());
        assertEquals(
            "Please correct the submitted CGPA",
            record.getRejectionReason()
        );
        assertEquals(reviewer, record.getReviewedBy());
        assertNotNull(record.getReviewedAt());
        verify(snapshotRepository, never())
            .save(any(VerifiedAcademicSnapshot.class));
    }

    @Test
    void reviewShouldFailWhenSubmissionVersionIsStale() {
        AcademicRecord record = pendingRecord();

        when(academicRecordRepository.findById(42L))
            .thenReturn(Optional.of(record));

        assertThrows(
            IllegalStateException.class,
            () -> academicService.approve(42L, 2L, "tpo@example.com")
        );

        verify(academicRecordRepository, never()).save(record);
        verify(snapshotRepository, never())
            .save(any(VerifiedAcademicSnapshot.class));
    }

    @Test
    void eligibilityReadShouldRejectUnverifiedRecord() {
        AcademicRecord record = pendingRecord();

        when(academicRecordRepository
            .findByStudentProfile_User_Email("student@example.com"))
            .thenReturn(Optional.of(record));

        assertThrows(
            IllegalStateException.class,
            () -> academicService.requireVerifiedAcademicForEligibility(
                "student@example.com"
            )
        );

        verify(snapshotRepository, never())
            .findByAcademicRecord_IdAndSubmissionVersion(42L, 3L);
    }

    @Test
    void eligibilityReadShouldReturnMatchingVerifiedSnapshot() {
        AcademicRecord record = pendingRecord();
        record.setStatus(AcademicVerificationStatus.VERIFIED);

        User reviewer = new User();
        LocalDateTime verifiedAt = LocalDateTime.now();
        VerifiedAcademicSnapshot snapshot =
            new VerifiedAcademicSnapshot(record, reviewer, verifiedAt);

        when(academicRecordRepository
            .findByStudentProfile_User_Email("student@example.com"))
            .thenReturn(Optional.of(record));
        when(snapshotRepository
            .findByAcademicRecord_IdAndSubmissionVersion(42L, 3L))
            .thenReturn(Optional.of(snapshot));

        var response = academicService
            .requireVerifiedAcademicForEligibility("student@example.com");

        assertEquals(42L, response.academicRecordId());
        assertEquals(3L, response.submissionVersion());
        assertEquals(new BigDecimal("8.25"), response.cgpa());
        assertEquals(verifiedAt, response.verifiedAt());
    }

    private AcademicRecord pendingRecord() {
        AcademicRecord record = new AcademicRecord();
        record.setId(42L);
        record.setSubmissionVersion(3L);
        record.setStatus(AcademicVerificationStatus.PENDING_VERIFICATION);
        record.setTenthPercentage(new BigDecimal("85.50"));
        record.setTwelfthPercentage(new BigDecimal("88.00"));
        record.setDiplomaPercentage(null);
        record.setCgpa(new BigDecimal("8.25"));
        record.setBacklogCount(0);
        record.setGapYears(0);
        record.setSubmittedAt(LocalDateTime.now());
        return record;
    }
}
