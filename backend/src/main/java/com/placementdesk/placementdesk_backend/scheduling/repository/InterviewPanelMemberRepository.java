package com.placementdesk.placementdesk_backend.scheduling.repository;

import com.placementdesk.placementdesk_backend.scheduling.entity.InterviewPanelMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewPanelMemberRepository extends JpaRepository<InterviewPanelMember, Long> {

    boolean existsByPanelIdAndEmailIgnoreCase(Long panelId, String email);

    boolean existsByPanelIdAndEmailIgnoreCaseAndIdNot(Long panelId, String email, Long id);

    List<InterviewPanelMember> findByPanelIdOrderByNameAsc(Long panelId);

    List<InterviewPanelMember> findByPanelIdAndIsActiveTrueOrderByNameAsc(Long panelId);

    Optional<InterviewPanelMember> findByIdAndIsActiveTrue(Long id);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT m FROM InterviewPanelMember m WHERE m.id = :id")
    Optional<InterviewPanelMember> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
