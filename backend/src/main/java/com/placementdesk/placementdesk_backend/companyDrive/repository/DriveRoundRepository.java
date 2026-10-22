package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DriveRoundRepository extends JpaRepository<DriveRound, Long> {

    List<DriveRound> findByDrive_IdOrderByRoundSequenceAsc(Long driveId);

    Optional<DriveRound> findByDrive_IdAndRoundSequence(Long driveId, Integer roundSequence);

    boolean existsByDrive_IdAndRoundSequence(Long driveId, Integer roundSequence);

    Optional<DriveRound> findByIdAndDrive_Id(Long roundId, Long driveId);

    List<DriveRound> findByDrive_IdAndRoundSequenceGreaterThanOrderByRoundSequenceAsc(Long driveId, Integer roundSequence);

    long countByDrive_Id(Long driveId);
}
