package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewRoomRepository extends JpaRepository<InterviewRoom, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<InterviewRoom> findByIsActiveTrueOrderByNameAsc();

    List<InterviewRoom> findAllByOrderByNameAsc();

    Optional<InterviewRoom> findByIdAndIsActiveTrue(Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT r FROM InterviewRoom r WHERE r.id = :id")
    Optional<InterviewRoom> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
