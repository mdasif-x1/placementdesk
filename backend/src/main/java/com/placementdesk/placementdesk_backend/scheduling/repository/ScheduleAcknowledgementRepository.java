package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.ScheduleAcknowledgement;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScheduleAcknowledgementRepository extends JpaRepository<ScheduleAcknowledgement, Long> {

    boolean existsByStudent_IdAndAllocation_IdAndScheduleVersion(
        Long studentId,
        Long allocationId,
        int scheduleVersion
    );

    Optional<ScheduleAcknowledgement> findByStudent_IdAndAllocation_IdAndScheduleVersion(
        Long studentId,
        Long allocationId,
        int scheduleVersion
    );

    List<ScheduleAcknowledgement> findByAllocation_Id(Long allocationId);

    long countByAllocation_IdAndScheduleVersion(Long allocationId, int scheduleVersion);

    @Query("""
        SELECT a FROM ScheduleAcknowledgement a
        JOIN FETCH a.student s
        WHERE a.allocation.id = :allocationId
        ORDER BY a.acknowledgedAt DESC
    """)
    List<ScheduleAcknowledgement> findByAllocationIdWithDetails(@Param("allocationId") Long allocationId);

    @Query("""
        SELECT a FROM ScheduleAcknowledgement a
        WHERE a.student.id = :studentId
          AND a.allocation.id IN :allocationIds
    """)
    List<ScheduleAcknowledgement> findByStudentIdAndAllocationIds(
        @Param("studentId") Long studentId,
        @Param("allocationIds") List<Long> allocationIds
    );
}
