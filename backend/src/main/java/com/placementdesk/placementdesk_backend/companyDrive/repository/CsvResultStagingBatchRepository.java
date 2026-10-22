package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingBatch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CsvResultStagingBatchRepository extends JpaRepository<CsvResultStagingBatch, Long> {

    List<CsvResultStagingBatch> findByRound_IdOrderByCreatedAtDesc(Long roundId);

    Optional<CsvResultStagingBatch> findByIdAndRound_Id(Long batchId, Long roundId);

    List<CsvResultStagingBatch> findByStatusInAndCreatedAtBefore(List<String> statuses, java.time.LocalDateTime cutoff);
}
