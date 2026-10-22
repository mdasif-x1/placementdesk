package com.placementdesk.placementdesk_backend.companyDrive.entity;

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
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "drive_rounds",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_drive_round_sequence",
            columnNames = {"drive_id", "round_sequence"}
        )
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
public class DriveRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drive_id", nullable = false)
    private DriveDraft drive;

    @Column(name = "round_sequence", nullable = false)
    private Integer roundSequence;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "round_type", nullable = false, length = 50)
    private String roundType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "prerequisite_rule", nullable = false, length = 50)
    private String prerequisiteRule = "QUALIFIED_PREVIOUS_ROUND";

    @Column(nullable = false, length = 30)
    private String status = "PENDING";

    @Column(name = "results_published", nullable = false)
    private boolean resultsPublished = false;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public DriveRound() {
    }

    public DriveRound(
        DriveDraft drive,
        Integer roundSequence,
        String name,
        String roundType,
        String description,
        String prerequisiteRule
    ) {
        this.drive = drive;
        this.roundSequence = roundSequence;
        this.name = name;
        this.roundType = roundType;
        this.description = description;
        this.prerequisiteRule = prerequisiteRule != null ? prerequisiteRule : "QUALIFIED_PREVIOUS_ROUND";
        this.status = "PENDING";
        this.resultsPublished = false;
    }
}
