package com.placementdesk.placementdesk_backend.studentProfile.repository;

import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentProfileRepository extends JpaRepository<StudentProfile, Long> {
    boolean existsByRollNumber(String rollNumber);
}
