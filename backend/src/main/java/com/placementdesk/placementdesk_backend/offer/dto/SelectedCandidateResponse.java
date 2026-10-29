package com.placementdesk.placementdesk_backend.offer.dto;

public record SelectedCandidateResponse(
    Long studentId,
    String fullName,
    String rollNumber,
    String email,
    Long finalRoundId,
    String finalRoundName,
    Integer finalRoundSequence,
    String qualificationStatus,
    String score,
    boolean hasActiveOffer,
    Long existingOfferId,
    String existingOfferStatus,
    Integer existingOfferVersion
) {}
