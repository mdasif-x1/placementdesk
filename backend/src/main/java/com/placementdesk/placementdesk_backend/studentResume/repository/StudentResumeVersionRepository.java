package com.placementdesk.placementdesk_backend.studentResume.repository;

import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeVersion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentResumeVersionRepository
    extends JpaRepository<StudentResumeVersion, Long> {

    Optional<StudentResumeVersion>
    findTopByStudentProfile_IdOrderByVersionNumberDesc(
        Long studentProfileId
    );

    Optional<StudentResumeVersion>
    findByIdAndStudentProfile_Id(
        Long resumeVersionId,
        Long studentProfileId
    );

    Optional<StudentResumeVersion>
    findByIdAndStudentProfile_User_Email(
        Long resumeVersionId,
        String studentEmail
    );

    Page<StudentResumeVersion>
    findByStudentProfile_User_EmailOrderByVersionNumberDesc(
        String studentEmail,
        Pageable pageable
    );
}
