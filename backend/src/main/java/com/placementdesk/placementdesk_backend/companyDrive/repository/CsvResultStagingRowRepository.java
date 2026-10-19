package com.placementdesk.placementdesk_backend.companyDrive.repository;

import com.placementdesk.placementdesk_backend.companyDrive.entity.CsvResultStagingRow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CsvResultStagingRowRepository extends JpaRepository<CsvResultStagingRow, Long> {

    List<CsvResultStagingRow> findByBatch_IdOrderByRowIndexAsc(Long batchId);
}
