package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRoundResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriveRoundResultRepository extends JpaRepository<DriveRoundResult, Long> {

    List<DriveRoundResult> findByRound_Id(Long roundId);

    Optional<DriveRoundResult> findByRound_IdAndStudent_Id(Long roundId, Long studentId);

    List<DriveRoundResult> findByRound_IdAndStatus(Long roundId, String status);

    boolean existsByRound_Id(Long roundId);

    long countByRound_IdAndStatus(Long roundId, String status);

    List<DriveRoundResult> findByRound_Drive_IdAndStudent_Id(Long driveId, Long studentId);

    long countByRound_Drive_IdAndStatus(Long driveId, String status);

    List<DriveRoundResult> findByRound_Drive_Id(Long driveId);

    long countByRound_Id(Long roundId);
}
