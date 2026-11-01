package com.placementdesk.placementdesk_backend.studentProfile.repository;

import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentCertification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentCertificationRepository
    extends JpaRepository<StudentCertification, Long> {

    List<StudentCertification>
    findAllByStudentProfileIdOrderByDisplayOrderAscIdAsc(Long studentProfileId);

    void deleteAllByStudentProfileId(Long studentProfileId);
}
