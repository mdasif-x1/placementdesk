package com.placementdesk.placementdesk_backend.offer.repository;

import com.placementdesk.placementdesk_backend.offer.entity.PlacementOfferHistory;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PlacementOfferHistoryRepository extends JpaRepository<PlacementOfferHistory, Long> {

    List<PlacementOfferHistory> findByOffer_IdOrderByVersionDesc(Long offerId);

    List<PlacementOfferHistory> findByOffer_IdOrderByCreatedAtDesc(Long offerId);
}
