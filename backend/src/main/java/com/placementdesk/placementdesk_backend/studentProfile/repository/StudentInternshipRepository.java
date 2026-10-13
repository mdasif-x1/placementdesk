package com.placementdesk.placementdesk_backend.studentProfile.repository;

import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentInternship;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentInternshipRepository
    extends JpaRepository<StudentInternship, Long> {

    List<StudentInternship>
    findAllByStudentProfileIdOrderByDisplayOrderAscIdAsc(Long studentProfileId);

    void deleteAllByStudentProfileId(Long studentProfileId);
}
