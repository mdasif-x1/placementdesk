package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DriveApplicationRepository
    extends JpaRepository<DriveApplication, Long> {

    boolean existsByDrive_IdAndStudent_Id(
        Long driveId,
        Long studentId
    );

    Optional<DriveApplication> findByIdAndStudent_Id(
        Long applicationId,
        Long studentId
    );

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"drive", "drive.company"})
    java.util.List<DriveApplication> findByStudent_IdOrderByAppliedAtDesc(
        Long studentId
    );
}
