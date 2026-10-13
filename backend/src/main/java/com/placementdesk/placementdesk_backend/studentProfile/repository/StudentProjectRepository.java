package com.placementdesk.placementdesk_backend.studentProfile.repository;

import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProject;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentProjectRepository
    extends JpaRepository<StudentProject, Long> {

    List<StudentProject> findAllByStudentProfileIdOrderByDisplayOrderAscIdAsc(
        Long studentProfileId
    );

    void deleteAllByStudentProfileId(Long studentProfileId);
}
