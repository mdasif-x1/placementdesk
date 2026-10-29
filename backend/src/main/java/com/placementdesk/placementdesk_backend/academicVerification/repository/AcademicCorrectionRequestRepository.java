package com.placementdesk.placementdesk_backend.academicVerification.repository;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionRequest;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicCorrectionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AcademicCorrectionRequestRepository
    extends JpaRepository<AcademicCorrectionRequest, Long> {

    boolean existsByAcademicRecord_IdAndStatus(
        Long academicRecordId,
        AcademicCorrectionStatus status
    );

    @EntityGraph(attributePaths = {
        "academicRecord",
        "academicRecord.studentProfile",
        "academicRecord.studentProfile.user",
        "requestedBy"
    })
    Page<AcademicCorrectionRequest> findByStatusOrderByCreatedAtAsc(
        AcademicCorrectionStatus status,
        Pageable pageable
    );

    Page<AcademicCorrectionRequest>
    findByAcademicRecord_StudentProfile_User_EmailOrderByCreatedAtDesc(
        String studentEmail,
        Pageable pageable
    );

    Optional<AcademicCorrectionRequest>
    findByIdAndAcademicRecord_StudentProfile_User_Email(
        Long id,
        String studentEmail
    );

    long countByStatus(AcademicCorrectionStatus status);
}
