package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocationHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewAllocationHistoryRepository extends JpaRepository<InterviewAllocationHistory, Long> {

    @Query("""
        SELECT h FROM InterviewAllocationHistory h
        JOIN FETCH h.actor a
        WHERE h.allocation.id = :allocationId
        ORDER BY h.createdAt DESC, h.id DESC
    """)
    List<InterviewAllocationHistory> findByAllocationIdWithActor(@Param("allocationId") Long allocationId);

    List<InterviewAllocationHistory> findByAllocation_IdOrderByCreatedAtDesc(Long allocationId);
}
