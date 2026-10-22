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
}
