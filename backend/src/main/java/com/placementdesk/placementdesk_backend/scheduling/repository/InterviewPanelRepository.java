package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewPanelRepository extends JpaRepository<InterviewPanel, Long> {

    List<InterviewPanel> findAllByOrderByNameAsc();

    List<InterviewPanel> findByIsActiveTrueOrderByNameAsc();

    List<InterviewPanel> findByDriveIdOrderByNameAsc(Long driveId);

    List<InterviewPanel> findByDriveIdAndIsActiveTrueOrderByNameAsc(Long driveId);

    List<InterviewPanel> findByRoundIdOrderByNameAsc(Long roundId);

    List<InterviewPanel> findByRoundIdAndIsActiveTrueOrderByNameAsc(Long roundId);

    Optional<InterviewPanel> findByIdAndIsActiveTrue(Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT p FROM InterviewPanel p WHERE p.id = :id")
    Optional<InterviewPanel> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
