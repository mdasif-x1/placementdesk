package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.PublishedScheduleVersion;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PublishedScheduleVersionRepository extends JpaRepository<PublishedScheduleVersion, Long> {

    Optional<PublishedScheduleVersion> findTopByRound_IdOrderByScheduleVersionDesc(Long roundId);

    List<PublishedScheduleVersion> findByRound_IdOrderByScheduleVersionDesc(Long roundId);

    @Query("""
        SELECT v FROM PublishedScheduleVersion v
        JOIN FETCH v.publishedBy u
        WHERE v.round.id = :roundId
        ORDER BY v.scheduleVersion DESC
    """)
    List<PublishedScheduleVersion> findByRoundIdWithPublishedBy(@Param("roundId") Long roundId);
}
