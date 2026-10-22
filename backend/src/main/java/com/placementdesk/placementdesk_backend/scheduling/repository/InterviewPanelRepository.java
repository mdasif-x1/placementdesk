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
}
