package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResultCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriveRoundResultCorrectionRepository extends JpaRepository<DriveRoundResultCorrection, Long> {

    List<DriveRoundResultCorrection> findByResult_IdOrderByVersionNumberAsc(Long resultId);

    List<DriveRoundResultCorrection> findByRound_IdAndStudent_IdOrderByVersionNumberAsc(Long roundId, Long studentId);

    Optional<DriveRoundResultCorrection> findTopByRound_IdAndStudent_IdOrderByVersionNumberDesc(Long roundId, Long studentId);

    boolean existsByResult_Id(Long resultId);

    long countByRound_Id(Long roundId);
}
