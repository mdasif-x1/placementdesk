package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewAllocation;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewAllocationRepository extends JpaRepository<InterviewAllocation, Long> {

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.student s
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        LEFT JOIN FETCH a.panelMember m
        WHERE a.round.id = :roundId
        ORDER BY a.startTime ASC, a.id ASC
    """)
    List<InterviewAllocation> findByRoundIdWithDetails(@Param("roundId") Long roundId);

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.student s
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        LEFT JOIN FETCH a.panelMember m
        WHERE a.drive.id = :driveId
        ORDER BY a.startTime ASC, a.id ASC
    """)
    List<InterviewAllocation> findByDriveIdWithDetails(@Param("driveId") Long driveId);

    @Query("""
        SELECT a FROM InterviewAllocation a
        WHERE a.room.id = :roomId
          AND a.status = 'SCHEDULED'
          AND (:excludeAllocationId IS NULL OR a.id <> :excludeAllocationId)
          AND a.startTime < :endTime
          AND a.endTime > :startTime
    """)
    List<InterviewAllocation> findOverlappingRoomAllocations(
        @Param("roomId") Long roomId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("excludeAllocationId") Long excludeAllocationId
    );

    @Query("""
        SELECT a FROM InterviewAllocation a
        WHERE a.student.id = :studentId
          AND a.status = 'SCHEDULED'
          AND (:excludeAllocationId IS NULL OR a.id <> :excludeAllocationId)
          AND a.startTime < :endTime
          AND a.endTime > :startTime
    """)
    List<InterviewAllocation> findOverlappingStudentAllocations(
        @Param("studentId") Long studentId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("excludeAllocationId") Long excludeAllocationId
    );

    @Query("""
        SELECT a FROM InterviewAllocation a
        WHERE a.panelMember.id = :memberId
          AND a.status = 'SCHEDULED'
          AND (:excludeAllocationId IS NULL OR a.id <> :excludeAllocationId)
          AND a.startTime < :endTime
          AND a.endTime > :startTime
    """)
    List<InterviewAllocation> findOverlappingMemberAllocations(
        @Param("memberId") Long memberId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("excludeAllocationId") Long excludeAllocationId
    );

    @Query("""
        SELECT a FROM InterviewAllocation a
        WHERE a.panel.id = :panelId
          AND a.status = 'SCHEDULED'
          AND (:excludeAllocationId IS NULL OR a.id <> :excludeAllocationId)
          AND a.startTime < :endTime
          AND a.endTime > :startTime
    """)
    List<InterviewAllocation> findOverlappingPanelAllocations(
        @Param("panelId") Long panelId,
        @Param("startTime") LocalDateTime startTime,
        @Param("endTime") LocalDateTime endTime,
        @Param("excludeAllocationId") Long excludeAllocationId
    );

    Optional<InterviewAllocation> findByRound_IdAndStudent_IdAndStatus(
        Long roundId,
        Long studentId,
        String status
    );

    boolean existsByRound_IdAndStudent_IdAndStatus(
        Long roundId,
        Long studentId,
        String status
    );

    List<InterviewAllocation> findByRound_Id(Long roundId);

    List<InterviewAllocation> findByRound_IdAndStatus(Long roundId, String status);

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.student s
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        LEFT JOIN FETCH a.panelMember m
        WHERE a.round.id = :roundId
          AND a.status = 'SCHEDULED'
        ORDER BY a.startTime ASC, a.id ASC
    """)
    List<InterviewAllocation> findScheduledByRoundIdWithDetails(@Param("roundId") Long roundId);

    List<InterviewAllocation> findByRound_IdAndProposalStatus(Long roundId, String proposalStatus);

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.student s
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        LEFT JOIN FETCH a.panelMember m
        WHERE a.round.id = :roundId
          AND a.proposalStatus = 'PROPOSED'
        ORDER BY a.startTime ASC, a.id ASC
    """)
    List<InterviewAllocation> findProposalsByRoundIdWithDetails(@Param("roundId") Long roundId);

    void deleteByRound_IdAndProposalStatus(Long roundId, String proposalStatus);

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        LEFT JOIN FETCH a.panelMember m
        JOIN FETCH a.round rd
        JOIN FETCH a.drive d
        WHERE a.student.id = :studentId
          AND a.isPublished = true
        ORDER BY a.startTime ASC
    """)
    List<InterviewAllocation> findPublishedSchedulesForStudent(@Param("studentId") Long studentId);

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        LEFT JOIN FETCH a.panelMember m
        JOIN FETCH a.round rd
        JOIN FETCH a.drive d
        WHERE a.application.id = :applicationId
          AND a.isPublished = true
          AND a.status = 'SCHEDULED'
        ORDER BY a.startTime ASC
    """)
    List<InterviewAllocation> findPublishedSchedulesForApplication(@Param("applicationId") Long applicationId);

    @Query("""
        SELECT count(a) FROM InterviewAllocation a
        WHERE a.student.id = :studentId
          AND a.isPublished = true
          AND a.status = 'SCHEDULED'
          AND a.startTime >= :now
    """)
    long countUpcomingSchedulesForStudent(@Param("studentId") Long studentId, @Param("now") LocalDateTime now);

    @Query("""
        SELECT a FROM InterviewAllocation a
        JOIN FETCH a.room r
        JOIN FETCH a.panel p
        JOIN FETCH a.round rd
        JOIN FETCH a.drive d
        WHERE a.student.id = :studentId
          AND a.isPublished = true
          AND a.status = 'SCHEDULED'
          AND a.startTime >= :now
        ORDER BY a.startTime ASC
    """)
    List<InterviewAllocation> findNextUpcomingSchedulesForStudent(
        @Param("studentId") Long studentId,
        @Param("now") LocalDateTime now,
        Pageable pageable
    );
}
