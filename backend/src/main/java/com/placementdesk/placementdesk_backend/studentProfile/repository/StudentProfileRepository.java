package com.placementdesk.placementdesk_backend.studentProfile.repository;

import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StudentProfileRepository
    extends JpaRepository<StudentProfile, Long> {

    boolean existsByRollNumber(String rollNumber);

    Optional<StudentProfile> findByRollNumber(String rollNumber);

    Optional<StudentProfile> findByUser_Id(Long userId);

    java.util.List<StudentProfile> findByUser_IdIn(java.util.Collection<Long> userIds);
}
