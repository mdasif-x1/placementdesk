package com.placementdesk.placementdesk_backend.academicVerification.service;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionHistoryItemResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionQueueItemResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionSubmissionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicCorrectionValuesResponse;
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
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Service
public class AcademicCorrectionService {

    private final UserRepository userRepository;
    private final AcademicRecordRepository academicRecordRepository;
    private final AcademicCorrectionRequestRepository correctionRequestRepository;
    private final VerifiedAcademicSnapshotRepository snapshotRepository;

    public AcademicCorrectionService(
        UserRepository userRepository,
        AcademicRecordRepository academicRecordRepository,
        AcademicCorrectionRequestRepository correctionRequestRepository,
        VerifiedAcademicSnapshotRepository snapshotRepository
    ) {
        this.userRepository = userRepository;
        this.academicRecordRepository = academicRecordRepository;
        this.correctionRequestRepository = correctionRequestRepository;
        this.snapshotRepository = snapshotRepository;
    }

    @Transactional
    public AcademicCorrectionResponse requestCorrection(
        String studentEmail,
        AcademicCorrectionSubmissionRequest request
    ) {
        User student = requireUser(studentEmail);
        AcademicRecord record = requireAcademicRecord(studentEmail);

        if (record.getStatus() != AcademicVerificationStatus.VERIFIED) {
            throw new IllegalStateException(
                "Only verified academic records can have correction requests"
            );
        }

        if (correctionRequestRepository
            .existsByAcademicRecord_IdAndStatus(
                record.getId(),
                AcademicCorrectionStatus.PENDING
            )) {
            throw new IllegalStateException(
                "A correction request is already awaiting TPO review"
            );
        }

        requireSnapshot(record.getId(), record.getSubmissionVersion());

        AcademicCorrectionRequest correction =
            new AcademicCorrectionRequest();

        correction.setAcademicRecord(record);
        correction.setRequestedBy(student);
        correction.setBaseSubmissionVersion(record.getSubmissionVersion());
        correction.setProposedTenthPercentage(
            request.proposedTenthPercentage()
        );
        correction.setProposedTwelfthPercentage(
            request.proposedTwelfthPercentage()
        );
        correction.setProposedDiplomaPercentage(
            request.proposedDiplomaPercentage()
        );
        correction.setProposedCgpa(request.proposedCgpa());
        correction.setProposedBacklogCount(request.proposedBacklogCount());
        correction.setProposedGapYears(request.proposedGapYears());
        correction.setCorrectionReason(request.correctionReason().trim());
        correction.setStatus(AcademicCorrectionStatus.PENDING);

        return toResponse(correctionRequestRepository.save(correction));
    }

    @Transactional(readOnly = true)
    public Page<AcademicCorrectionQueueItemResponse> getPendingQueue(
        Pageable pageable
    ) {
        return correctionRequestRepository
            .findByStatusOrderByCreatedAtAsc(
                AcademicCorrectionStatus.PENDING,
                pageable
            )
            .map(this::toQueueItem);
    }

    @Transactional(readOnly = true)
    public Page<AcademicCorrectionHistoryItemResponse> getMyHistory(
        String studentEmail,
        Pageable pageable
    ) {
        return correctionRequestRepository
            .findByAcademicRecord_StudentProfile_User_EmailOrderByCreatedAtDesc(
                studentEmail,
                pageable
            )
            .map(this::toHistoryItem);
    }

    @Transactional
    public AcademicCorrectionResponse approve(
        Long correctionRequestId,
        Long expectedLockVersion,
        String reviewerEmail
    ) {
        AcademicCorrectionRequest correction = requirePendingCorrection(
            correctionRequestId,
            expectedLockVersion
        );

        AcademicRecord record = correction.getAcademicRecord();
        User reviewer = requireUser(reviewerEmail);
        LocalDateTime verifiedAt = LocalDateTime.now();

        record.setTenthPercentage(
            correction.getProposedTenthPercentage()
        );
        record.setTwelfthPercentage(
            correction.getProposedTwelfthPercentage()
        );
        record.setDiplomaPercentage(
            correction.getProposedDiplomaPercentage()
        );
        record.setCgpa(correction.getProposedCgpa());
        record.setBacklogCount(correction.getProposedBacklogCount());
        record.setGapYears(correction.getProposedGapYears());

        // Correction approval activates a new verified submission version.
        record.setSubmissionVersion(record.getSubmissionVersion() + 1);
        record.setStatus(AcademicVerificationStatus.VERIFIED);
        record.setSubmittedAt(verifiedAt);
        record.setReviewedBy(reviewer);
        record.setReviewedAt(verifiedAt);
        record.setRejectionReason(null);

        AcademicRecord updatedRecord =
            academicRecordRepository.save(record);

        // Preserve the approved values as a new immutable history snapshot.
        snapshotRepository.save(
            new VerifiedAcademicSnapshot(
                updatedRecord,
                reviewer,
                verifiedAt
            )
        );

        correction.setStatus(AcademicCorrectionStatus.APPROVED);
        correction.setReviewedBy(reviewer);
        correction.setReviewedAt(verifiedAt);
        correction.setDecisionReason(null);

        return toResponse(correctionRequestRepository.save(correction));
    }

    @Transactional
    public AcademicCorrectionResponse reject(
        Long correctionRequestId,
        Long expectedLockVersion,
        String reviewerEmail,
        String decisionReason
    ) {
        if (decisionReason == null || decisionReason.isBlank()) {
            throw new IllegalArgumentException(
                "A rejection reason is required"
            );
        }

        AcademicCorrectionRequest correction = requirePendingCorrection(
            correctionRequestId,
            expectedLockVersion
        );

        User reviewer = requireUser(reviewerEmail);
        LocalDateTime rejectedAt = LocalDateTime.now();

        // Rejection changes only the correction request.
        // The verified academic record and its snapshot stay unchanged.
        correction.setStatus(AcademicCorrectionStatus.REJECTED);
        correction.setReviewedBy(reviewer);
        correction.setReviewedAt(rejectedAt);
        correction.setDecisionReason(decisionReason.trim());

        return toResponse(correctionRequestRepository.save(correction));
    }

    private AcademicCorrectionRequest requirePendingCorrection(
        Long correctionRequestId,
        Long expectedLockVersion
    ) {
        AcademicCorrectionRequest correction =
            correctionRequestRepository.findById(correctionRequestId)
                .orElseThrow(() ->
                    new IllegalArgumentException(
                        "Academic correction request not found"
                    )
                );

        if (!Objects.equals(
            correction.getLockVersion(),
            expectedLockVersion
        )) {
            throw new IllegalStateException(
                "Correction request changed. Refresh the review queue."
            );
        }

        if (correction.getStatus() != AcademicCorrectionStatus.PENDING) {
            throw new IllegalStateException(
                "Only pending correction requests can be reviewed"
            );
        }

        AcademicRecord record = correction.getAcademicRecord();

        if (record.getStatus() != AcademicVerificationStatus.VERIFIED
            || !Objects.equals(
            record.getSubmissionVersion(),
            correction.getBaseSubmissionVersion()
        )) {
            throw new IllegalStateException(
                "The verified academic record changed. Refresh the correction request."
            );
        }

        return correction;
    }

    private AcademicRecord requireAcademicRecord(String studentEmail) {
        return academicRecordRepository
            .findByStudentProfile_User_Email(studentEmail)
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Academic record not found"
                )
            );
    }

    private VerifiedAcademicSnapshot requireSnapshot(
        Long academicRecordId,
        Long submissionVersion
    ) {
        return snapshotRepository
            .findByAcademicRecord_IdAndSubmissionVersion(
                academicRecordId,
                submissionVersion
            )
            .orElseThrow(() ->
                new IllegalStateException(
                    "Verified snapshot for the current submission was not found"
                )
            );
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "Authenticated account not found"
                )
            );
    }

    private AcademicCorrectionResponse toResponse(
        AcademicCorrectionRequest correction
    ) {
        return new AcademicCorrectionResponse(
            correction.getId(),
            correction.getBaseSubmissionVersion(),
            correction.getProposedTenthPercentage(),
            correction.getProposedTwelfthPercentage(),
            correction.getProposedDiplomaPercentage(),
            correction.getProposedCgpa(),
            correction.getProposedBacklogCount(),
            correction.getProposedGapYears(),
            correction.getCorrectionReason(),
            correction.getStatus(),
            correction.getCreatedAt(),
            correction.getReviewedAt(),
            correction.getDecisionReason()
        );
    }

    private AcademicCorrectionQueueItemResponse toQueueItem(
        AcademicCorrectionRequest correction
    ) {
        AcademicRecord record = correction.getAcademicRecord();
        StudentProfile profile = record.getStudentProfile();
        User student = profile.getUser();

        VerifiedAcademicSnapshot verifiedSnapshot = requireSnapshot(
            record.getId(),
            correction.getBaseSubmissionVersion()
        );

        return new AcademicCorrectionQueueItemResponse(
            correction.getId(),
            correction.getLockVersion(),
            profile.getFullName(),
            profile.getRollNumber(),
            student.getEmail(),
            profile.getBranch(),
            profile.getBatch(),
            correction.getBaseSubmissionVersion(),
            toValues(verifiedSnapshot),
            toProposedValues(correction),
            correction.getCorrectionReason(),
            correction.getStatus(),
            correction.getCreatedAt()
        );
    }

    private AcademicCorrectionHistoryItemResponse toHistoryItem(
        AcademicCorrectionRequest correction
    ) {
        AcademicRecord record = correction.getAcademicRecord();

        VerifiedAcademicSnapshot verifiedSnapshot = requireSnapshot(
            record.getId(),
            correction.getBaseSubmissionVersion()
        );

        User reviewer = correction.getReviewedBy();
        String reviewerName = reviewer == null ? null : reviewer.getEmail();

        return new AcademicCorrectionHistoryItemResponse(
            correction.getId(),
            correction.getBaseSubmissionVersion(),
            toValues(verifiedSnapshot),
            toProposedValues(correction),
            correction.getCorrectionReason(),
            correction.getStatus(),
            correction.getCreatedAt(),
            correction.getReviewedAt(),
            correction.getDecisionReason(),
            reviewerName
        );
    }

    private AcademicCorrectionValuesResponse toValues(
        VerifiedAcademicSnapshot snapshot
    ) {
        return new AcademicCorrectionValuesResponse(
            snapshot.getTenthPercentage(),
            snapshot.getTwelfthPercentage(),
            snapshot.getDiplomaPercentage(),
            snapshot.getCgpa(),
            snapshot.getBacklogCount(),
            snapshot.getGapYears()
        );
    }

    private AcademicCorrectionValuesResponse toProposedValues(
        AcademicCorrectionRequest correction
    ) {
        return new AcademicCorrectionValuesResponse(
            correction.getProposedTenthPercentage(),
            correction.getProposedTwelfthPercentage(),
            correction.getProposedDiplomaPercentage(),
            correction.getProposedCgpa(),
            correction.getProposedBacklogCount(),
            correction.getProposedGapYears()
        );
    }
}
