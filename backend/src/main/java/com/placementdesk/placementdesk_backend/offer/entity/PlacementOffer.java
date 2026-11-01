package com.placementdesk.placementdesk_backend.offer.entity;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Entity representing an official placement offer issued to a student by a company drive.
 * Offer version is incremented upon revisions, creating audit records in {@link PlacementOfferHistory}.
 */
@Entity
@Table(
    name = "placement_offers",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_offer_drive_student",
            columnNames = {"drive_id", "student_id"}
        )
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class PlacementOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drive_id", nullable = false)
    private DriveDraft drive;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(name = "role_designation", nullable = false, length = 150)
    private String roleDesignation;

    @Column(name = "compensation_text", nullable = false, length = 255)
    private String compensationText;

    @Column(name = "ctc_amount", precision = 12, scale = 2)
    private BigDecimal ctcAmount;

    @Column(name = "base_salary", precision = 12, scale = 2)
    private BigDecimal baseSalary;

    @Column(name = "bonus_amount", precision = 12, scale = 2)
    private BigDecimal bonusAmount;

    @Column(name = "joining_location", length = 150)
    private String joiningLocation;

    @Column(name = "tentative_joining_date")
    private LocalDate tentativeJoiningDate;

    @Column(name = "offer_letter_text", columnDefinition = "LONGTEXT")
    private String offerLetterText;

    @Column(name = "offer_category", nullable = false, length = 50)
    private String offerCategory = "REGULAR";

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false, length = 30)
    private String status = "ISSUED"; // ISSUED, ACCEPTED, REJECTED, DEFERRED, EXPIRED, WITHDRAWN

    @Column(nullable = false)
    private Integer version = 1;

    @Column(name = "response_at")
    private LocalDateTime responseAt;

    @Column(name = "response_notes", columnDefinition = "TEXT")
    private String responseNotes;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "withdrawal_reason", columnDefinition = "TEXT")
    private String withdrawalReason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issued_by_user_id", nullable = false)
    private User issuedBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isExpired() {
        return "EXPIRED".equalsIgnoreCase(this.status) ||
            (this.expiresAt != null && LocalDateTime.now().isAfter(this.expiresAt) && !"ACCEPTED".equalsIgnoreCase(this.status));
    }
}
