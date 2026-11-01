package com.placementdesk.placementdesk_backend.offer.repository;

import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PlacementOfferRepository extends JpaRepository<PlacementOffer, Long> {

    Optional<PlacementOffer> findByDrive_IdAndStudent_Id(Long driveId, Long studentId);

    boolean existsByDrive_IdAndStudent_Id(Long driveId, Long studentId);

    boolean existsByDrive_IdAndStudent_IdAndStatusIn(Long driveId, Long studentId, List<String> statuses);

    List<PlacementOffer> findByStudent_IdOrderByCreatedAtDesc(Long studentId);

    List<PlacementOffer> findByStudent_IdOrderByCreatedAtDesc(Long studentId, Pageable pageable);

    List<PlacementOffer> findByDrive_Id(Long driveId);

    Page<PlacementOffer> findByDrive_Id(Long driveId, Pageable pageable);

    Page<PlacementOffer> findByStatus(String status, Pageable pageable);

    Page<PlacementOffer> findByDrive_IdAndStatus(Long driveId, String status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM PlacementOffer o WHERE o.id = :id")
    Optional<PlacementOffer> findByIdForUpdate(@Param("id") Long id);

    List<PlacementOffer> findByStatusAndExpiresAtBefore(String status, LocalDateTime threshold);

    long countByStudent_IdAndStatus(Long studentId, String status);

    long countByDrive_Id(Long driveId);

    long countByDrive_IdAndStatus(Long driveId, String status);

    long countByStatus(String status);

    List<PlacementOffer> findByStudent_IdAndStatusOrderByExpiresAtAsc(Long studentId, String status);
}
