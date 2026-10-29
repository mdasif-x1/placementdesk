package com.placementdesk.placementdesk_backend.offer.entity;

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
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Historical audit log of all placement offer revisions, responses, and state changes.
 */
@Entity
@Table(name = "placement_offer_history")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class PlacementOfferHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offer_id", nullable = false)
    private PlacementOffer offer;

    @Column(nullable = false)
    private Integer version;

    @Column(name = "role_designation", nullable = false, length = 150)
    private String roleDesignation;

    @Column(name = "compensation_text", nullable = false, length = 255)
    private String compensationText;

    @Column(name = "ctc_amount", precision = 12, scale = 2)
    private BigDecimal ctcAmount;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(nullable = false, length = 50)
    private String action; // ISSUED, REVISED, ACCEPTED, REJECTED, DEFERRED, EXPIRED, WITHDRAWN

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private User actor;

    @Column(name = "actor_role", nullable = false, length = 30)
    private String actorRole; // TPO, STUDENT, SYSTEM

    @Column(columnDefinition = "TEXT")
    private String notes;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public PlacementOfferHistory(
        PlacementOffer offer,
        Integer version,
        String roleDesignation,
        String compensationText,
        BigDecimal ctcAmount,
        LocalDateTime expiresAt,
        String status,
        String action,
        User actor,
        String actorRole,
        String notes
    ) {
        this.offer = offer;
        this.version = version;
        this.roleDesignation = roleDesignation;
        this.compensationText = compensationText;
        this.ctcAmount = ctcAmount;
        this.expiresAt = expiresAt;
        this.status = status;
        this.action = action;
        this.actor = actor;
        this.actorRole = actorRole;
        this.notes = notes;
    }
}
