package com.placementdesk.placementdesk_backend.studentResume.repository;

import com.placementdesk.placementdesk_backend.studentResume.entity.StudentResumeSelection;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentResumeSelectionRepository
    extends JpaRepository<StudentResumeSelection, Long> {
}
