package com.placementdesk.placementdesk_backend.academicVerification.repository;

import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicRecord;
import com.placementdesk.placementdesk_backend.academicVerification.entity.AcademicVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AcademicRecordRepository
    extends JpaRepository<AcademicRecord, Long> {

    Optional<AcademicRecord> findByStudentProfile_User_Email(String email);

    Optional<AcademicRecord> findByStudentProfile_Id(Long studentProfileId);

    java.util.List<AcademicRecord> findByStudentProfile_User_IdIn(java.util.Collection<Long> userIds);

    @EntityGraph(attributePaths = {
        "studentProfile",
        "studentProfile.user"
    })
    Page<AcademicRecord> findByStatusOrderBySubmittedAtAsc(
        AcademicVerificationStatus status,
        Pageable pageable
    );

    long countByStatus(AcademicVerificationStatus status);
}
