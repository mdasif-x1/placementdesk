package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAvailabilitySlot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InterviewAvailabilitySlotRepository extends JpaRepository<InterviewAvailabilitySlot, Long> {

    List<InterviewAvailabilitySlot> findByPanelMemberIdOrderByStartTimeAsc(Long panelMemberId);

    List<InterviewAvailabilitySlot> findByPanelMemberIdAndIsActiveTrueOrderByStartTimeAsc(Long panelMemberId);

    @Query("""
        SELECT s FROM InterviewAvailabilitySlot s
        WHERE s.panelMember.id = :panelMemberId
          AND s.isActive = true
          AND (:slotId IS NULL OR s.id <> :slotId)
          AND s.startTime < :endTime
          AND s.endTime > :startTime
    """)
    List<InterviewAvailabilitySlot> findOverlappingActiveSlots(
        @Param("panelMemberId") Long panelMemberId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("slotId") Long slotId
    );

    @Query("""
        SELECT s FROM InterviewAvailabilitySlot s
        WHERE s.panelMember.id = :panelMemberId
          AND (:activeOnly = false OR s.isActive = true)
          AND (:startDate IS NULL OR s.endTime >= :startDate)
          AND (:endDate IS NULL OR s.startTime <= :endDate)
        ORDER BY s.startTime ASC
    """)
    List<InterviewAvailabilitySlot> findSlotsWithFilters(
        @Param("panelMemberId") Long panelMemberId,
        @Param("activeOnly") boolean activeOnly,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("""
        SELECT COUNT(s) > 0 FROM InterviewAvailabilitySlot s
        WHERE s.panelMember.id = :panelMemberId
          AND s.isActive = true
          AND s.startTime <= :startTime
          AND s.endTime >= :endTime
    """)
    boolean hasCoveringActiveAvailabilitySlot(
        @Param("panelMemberId") Long panelMemberId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime
    );
}
