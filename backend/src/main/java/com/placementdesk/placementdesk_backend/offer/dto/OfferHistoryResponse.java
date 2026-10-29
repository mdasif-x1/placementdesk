package com.placementdesk.placementdesk_backend.offer.dto;

import com.placementdesk.placementdesk_backend.offer.entity.PlacementOfferHistory;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OfferHistoryResponse(
    Long id,
    Long offerId,
    Integer version,
    String roleDesignation,
    String compensationText,
    BigDecimal ctcAmount,
    LocalDateTime expiresAt,
    String status,
    String action,
    String actor,
    String actorRole,
    String notes,
    LocalDateTime createdAt
) {
    public static OfferHistoryResponse from(PlacementOfferHistory history) {
        String actor = history.getActor() != null ? history.getActor().getEmail() : "—";
        return new OfferHistoryResponse(
            history.getId(),
            history.getOffer() != null ? history.getOffer().getId() : null,
            history.getVersion(),
            history.getRoleDesignation(),
            history.getCompensationText(),
            history.getCtcAmount(),
            history.getExpiresAt(),
            history.getStatus(),
            history.getAction(),
            actor,
            history.getActorRole(),
            history.getNotes(),
            history.getCreatedAt()
        );
    }
}
