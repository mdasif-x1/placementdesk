package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewSession;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewSessionRepository extends JpaRepository<InterviewSession, Long> {

    Optional<InterviewSession> findByAllocation_Id(Long allocationId);

    boolean existsByAllocation_Id(Long allocationId);

    List<InterviewSession> findByRound_Id(Long roundId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM InterviewSession s WHERE s.id = :id")
    Optional<InterviewSession> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        SELECT s FROM InterviewSession s
        JOIN FETCH s.allocation a
        JOIN FETCH s.student u
        JOIN FETCH s.drive d
        JOIN FETCH s.round rd
        LEFT JOIN FETCH s.panel p
        LEFT JOIN FETCH s.panelMember m
        LEFT JOIN FETCH s.room r
        WHERE s.round.id = :roundId
          AND (:panelId IS NULL OR s.panel.id = :panelId)
          AND (:roomId IS NULL OR s.room.id = :roomId)
        ORDER BY a.startTime ASC, s.id ASC
    """)
    List<InterviewSession> findBoardSessionsWithFilters(
        @Param("roundId") Long roundId,
        @Param("panelId") Long panelId,
        @Param("roomId") Long roomId
    );

    @Query("""
        SELECT s FROM InterviewSession s
        JOIN FETCH s.allocation a
        JOIN FETCH s.student u
        JOIN FETCH s.drive d
        JOIN FETCH s.round rd
        LEFT JOIN FETCH s.panel p
        LEFT JOIN FETCH s.panelMember m
        LEFT JOIN FETCH s.room r
        WHERE s.id = :id
    """)
    Optional<InterviewSession> findByIdWithDetails(@Param("id") Long id);

    long countByRound_IdAndState(Long roundId, String state);

    @Query("""
        SELECT s FROM InterviewSession s
        WHERE s.drive.id = :driveId
          AND s.state IN ('SCHEDULED', 'CHECKED_IN', 'WAITING', 'IN_PROGRESS')
    """)
    List<InterviewSession> findActiveSessionsByDriveId(@Param("driveId") Long driveId);

    long countByState(String state);

    long countByStateIn(java.util.Collection<String> states);
}
