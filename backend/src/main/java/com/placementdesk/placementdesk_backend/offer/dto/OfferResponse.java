package com.placementdesk.placementdesk_backend.offer.dto;

import com.placementdesk.placementdesk_backend.offer.entity.PlacementOffer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record OfferResponse(
    Long id,
    Long driveId,
    String companyName,
    String driveTitle,
    Long studentId,
    String studentName,
    String studentEmail,
    String studentRollNumber,
    String roleDesignation,
    String compensationText,
    BigDecimal ctcAmount,
    BigDecimal baseSalary,
    BigDecimal bonusAmount,
    String joiningLocation,
    LocalDate tentativeJoiningDate,
    String offerLetterText,
    String offerCategory,
    LocalDateTime expiresAt,
    String status,
    Integer version,
    LocalDateTime responseAt,
    String responseNotes,
    LocalDateTime withdrawnAt,
    String withdrawalReason,
    String issuedBy,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    boolean isExpired
) {
    public OfferResponse(
        Long id,
        Long driveId,
        String companyName,
        String driveTitle,
        Long studentId,
        String studentName,
        String studentEmail,
        String studentRollNumber,
        String roleDesignation,
        String compensationText,
        BigDecimal ctcAmount,
        BigDecimal baseSalary,
        BigDecimal bonusAmount,
        String joiningLocation,
        LocalDate tentativeJoiningDate,
        String offerLetterText,
        String offerCategory,
        LocalDateTime expiresAt,
        String status,
        Integer version,
        LocalDateTime responseAt,
        String responseNotes,
        String issuedBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean isExpired
    ) {
        this(
            id, driveId, companyName, driveTitle, studentId, studentName, studentEmail,
            studentRollNumber, roleDesignation, compensationText, ctcAmount, baseSalary,
            bonusAmount, joiningLocation, tentativeJoiningDate, offerLetterText,
            offerCategory, expiresAt, status, version, responseAt, responseNotes,
            null, null, issuedBy, createdAt, updatedAt, isExpired
        );
    }

    public static OfferResponse from(PlacementOffer offer, com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile profile) {
        String companyName = offer.getDrive() != null && offer.getDrive().getCompany() != null
            ? offer.getDrive().getCompany().getName() : "—";
        String driveTitle = offer.getDrive() != null ? offer.getDrive().getTitle() : "—";
        String studentName = profile != null ? profile.getFullName()
            : (offer.getStudent() != null ? offer.getStudent().getEmail() : "—");
        String studentEmail = offer.getStudent() != null ? offer.getStudent().getEmail() : "—";
        String studentRollNumber = profile != null ? profile.getRollNumber() : "—";
        String issuedBy = offer.getIssuedBy() != null ? offer.getIssuedBy().getEmail() : "—";

        return new OfferResponse(
            offer.getId(),
            offer.getDrive() != null ? offer.getDrive().getId() : null,
            companyName,
            driveTitle,
            offer.getStudent() != null ? offer.getStudent().getId() : null,
            studentName,
            studentEmail,
            studentRollNumber,
            offer.getRoleDesignation(),
            offer.getCompensationText(),
            offer.getCtcAmount(),
            offer.getBaseSalary(),
            offer.getBonusAmount(),
            offer.getJoiningLocation(),
            offer.getTentativeJoiningDate(),
            offer.getOfferLetterText(),
            offer.getOfferCategory(),
            offer.getExpiresAt(),
            offer.getStatus(),
            offer.getVersion(),
            offer.getResponseAt(),
            offer.getResponseNotes(),
            offer.getWithdrawnAt(),
            offer.getWithdrawalReason(),
            issuedBy,
            offer.getCreatedAt(),
            offer.getUpdatedAt(),
            offer.isExpired()
        );
    }

    public static OfferResponse from(PlacementOffer offer) {
        return from(offer, null);
    }
}
