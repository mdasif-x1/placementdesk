package com.placementdesk.placementdesk_backend.academicVerification.service;

import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicRecordResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicReviewQueueItemResponse;
import com.placementdesk.placementdesk_backend.academicVerification.dto.AcademicSubmissionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.dto.VerifiedAcademicEligibilityResponse;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import com.placementdesk.placementdesk_backend.academicVerification.entity.VerifiedAcademicSnapshot;
import com.placementdesk.placementdesk_backend.academicVerification.repository.AcademicRecordRepository;
import com.placementdesk.placementdesk_backend.academicVerification.repository.VerifiedAcademicSnapshotRepository;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.identity.repository.UserRepository;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import com.placementdesk.placementdesk_backend.studentProfile.repository.StudentProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;

@Service
public class AcademicVerificationService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final AcademicRecordRepository academicRecordRepository;
    private final VerifiedAcademicSnapshotRepository snapshotRepository;

    public AcademicVerificationService(
        UserRepository userRepository,
        StudentProfileRepository studentProfileRepository,
        AcademicRecordRepository academicRecordRepository,
        VerifiedAcademicSnapshotRepository snapshotRepository
    ) {
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.academicRecordRepository = academicRecordRepository;
        this.snapshotRepository = snapshotRepository;
    }

    @Transactional
    public AcademicRecordResponse submit(
        String studentEmail,
        AcademicSubmissionRequest request
    ) {
        User student = requireUser(studentEmail);

        StudentProfile profile = studentProfileRepository
            .findByUser_Id(student.getId())
            .orElseThrow(() ->
                new IllegalArgumentException("Student profile not found")
            );

        AcademicRecord record = academicRecordRepository
            .findByStudentProfile_User_Email(studentEmail)
            .orElseGet(() -> newAcademicRecord(profile));

        if (record.getId() != null) {
            if (record.getStatus()
                == AcademicVerificationStatus.PENDING_VERIFICATION) {
                throw new IllegalStateException(
                    "Academic record is already awaiting TPO verification"
                );
            }

            if (record.getStatus()
                == AcademicVerificationStatus.VERIFIED) {
                throw new IllegalStateException(
                    "Verified academic records must be changed through a correction request"
                );
            }

            // A rejected submission can be corrected and submitted again.
            record.setSubmissionVersion(record.getSubmissionVersion() + 1);
        }

        record.setTenthPercentage(request.tenthPercentage());
        record.setTwelfthPercentage(request.twelfthPercentage());
        record.setDiplomaPercentage(request.diplomaPercentage());
        record.setCgpa(request.cgpa());
        record.setBacklogCount(request.backlogCount());
        record.setGapYears(request.gapYears());
        record.setStatus(AcademicVerificationStatus.PENDING_VERIFICATION);
        record.setSubmittedAt(LocalDateTime.now());
        record.setReviewedBy(null);
        record.setReviewedAt(null);
        record.setRejectionReason(null);

        return toResponse(academicRecordRepository.save(record));
    }

    @Transactional(readOnly = true)
    public Optional<AcademicRecordResponse> getMyRecord(String studentEmail) {
        return academicRecordRepository
            .findByStudentProfile_User_Email(studentEmail)
            .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<AcademicReviewQueueItemResponse> getPendingQueue(
        Pageable pageable
    ) {
        return academicRecordRepository
            .findByStatusOrderBySubmittedAtAsc(
                AcademicVerificationStatus.PENDING_VERIFICATION,
                pageable
            )
            .map(this::toQueueItem);
    }

    @Transactional
    public AcademicRecordResponse approve(
        Long recordId,
        Long expectedSubmissionVersion,
        String reviewerEmail
    ) {
        AcademicRecord record = requirePendingRecord(
            recordId,
            expectedSubmissionVersion
        );
        User reviewer = requireUser(reviewerEmail);
        LocalDateTime verifiedAt = LocalDateTime.now();

        record.setStatus(AcademicVerificationStatus.VERIFIED);
        record.setReviewedBy(reviewer);
        record.setReviewedAt(verifiedAt);
        record.setRejectionReason(null);

        AcademicRecord approvedRecord =
            academicRecordRepository.save(record);

        snapshotRepository.save(
            new VerifiedAcademicSnapshot(
                approvedRecord,
                reviewer,
                verifiedAt
            )
        );

        return toResponse(approvedRecord);
    }

    @Transactional
    public AcademicRecordResponse reject(
        Long recordId,
        Long expectedSubmissionVersion,
        String reviewerEmail,
        String reason
    ) {
        AcademicRecord record = requirePendingRecord(
            recordId,
            expectedSubmissionVersion
        );
        User reviewer = requireUser(reviewerEmail);
        LocalDateTime rejectedAt = LocalDateTime.now();

        record.setStatus(AcademicVerificationStatus.REJECTED);
        record.setReviewedBy(reviewer);
        record.setReviewedAt(rejectedAt);
        record.setRejectionReason(reason.trim());

        return toResponse(academicRecordRepository.save(record));
    }

    @Transactional(readOnly = true)
    public VerifiedAcademicEligibilityResponse
    requireVerifiedAcademicForEligibility(String studentEmail) {

        AcademicRecord record = academicRecordRepository
            .findByStudentProfile_User_Email(studentEmail)
            .orElseThrow(() ->
                new IllegalStateException(
                    "Academic record must be submitted and verified"
                )
            );

        if (record.getStatus() != AcademicVerificationStatus.VERIFIED) {
            throw new IllegalStateException(
                "Academic record must be verified before eligibility evaluation"
            );
        }

        VerifiedAcademicSnapshot snapshot = snapshotRepository
            .findByAcademicRecord_IdAndSubmissionVersion(
                record.getId(),
                record.getSubmissionVersion()
            )
            .orElseThrow(() ->
                new IllegalStateException(
                    "Verified snapshot for the current submission was not found"
                )
            );

        return new VerifiedAcademicEligibilityResponse(
            record.getId(),
            snapshot.getSubmissionVersion(),
            snapshot.getTenthPercentage(),
            snapshot.getTwelfthPercentage(),
            snapshot.getDiplomaPercentage(),
            snapshot.getCgpa(),
            snapshot.getBacklogCount(),
            snapshot.getGapYears(),
            snapshot.getVerifiedAt()
        );
    }

    private AcademicRecord requirePendingRecord(
        Long recordId,
        Long expectedSubmissionVersion
    ) {
        AcademicRecord record = academicRecordRepository.findById(recordId)
            .orElseThrow(() ->
                new IllegalArgumentException("Academic record not found")
            );

        if (!Objects.equals(
            record.getSubmissionVersion(),
            expectedSubmissionVersion
        )) {
            throw new IllegalStateException(
                "Academic submission changed. Refresh the review queue."
            );
        }

        if (record.getStatus()
            != AcademicVerificationStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException(
                "Only pending academic submissions can be reviewed"
            );
        }

        return record;
    }

    private AcademicRecord newAcademicRecord(StudentProfile profile) {
        AcademicRecord record = new AcademicRecord();
        record.setStudentProfile(profile);
        return record;
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() ->
                new IllegalArgumentException("Authenticated account not found")
            );
    }

    private AcademicRecordResponse toResponse(AcademicRecord record) {
        return new AcademicRecordResponse(
            record.getId(),
            record.getTenthPercentage(),
            record.getTwelfthPercentage(),
            record.getDiplomaPercentage(),
            record.getCgpa(),
            record.getBacklogCount(),
            record.getGapYears(),
            record.getStatus(),
            record.getSubmissionVersion(),
            record.getSubmittedAt(),
            record.getReviewedAt(),
            record.getRejectionReason()
        );
    }

    private AcademicReviewQueueItemResponse toQueueItem(
        AcademicRecord record
    ) {
        StudentProfile profile = record.getStudentProfile();
        User student = profile.getUser();

        return new AcademicReviewQueueItemResponse(
            record.getId(),
            profile.getFullName(),
            profile.getRollNumber(),
            student.getEmail(),
            profile.getBranch(),
            profile.getBatch(),
            record.getTenthPercentage(),
            record.getTwelfthPercentage(),
            record.getDiplomaPercentage(),
            record.getCgpa(),
            record.getBacklogCount(),
            record.getGapYears(),
            record.getStatus(),
            record.getSubmissionVersion(),
            record.getSubmittedAt()
        );
    }
}