package com.placementdesk.placementdesk_backend.academicVerification.repository;

import com.placementdesk.placementdesk_backend.academicVerification.entity.VerifiedAcademicSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VerifiedAcademicSnapshotRepository
    extends JpaRepository<VerifiedAcademicSnapshot, Long> {

    Optional<VerifiedAcademicSnapshot>
    findByAcademicRecord_IdAndSubmissionVersion(
        Long academicRecordId,
        Long submissionVersion
    );

    boolean existsByAcademicRecord_IdAndSubmissionVersion(
        Long academicRecordId,
        Long submissionVersion
    );
}
