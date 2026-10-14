
package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveCriteriaSnapshot;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DriveCriteriaSnapshotRepository
    extends JpaRepository<DriveCriteriaSnapshot, Long> {

    List<DriveCriteriaSnapshot> findAllByDrive_IdOrderByCriteriaVersionDesc(
        Long driveId
    );

    Optional<DriveCriteriaSnapshot>
    findTopByDrive_IdOrderByCriteriaVersionDesc(Long driveId);

    boolean existsByDrive_IdAndCriteriaVersion(
        Long driveId,
        Integer criteriaVersion
    );
}
