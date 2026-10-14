
package com.placementdesk.placementdesk_backend.companyDrive.entity;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "drive_criteria_snapshots",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_drive_criteria_version",
            columnNames = {"drive_id", "criteria_version"}
        )
    }
)
public class DriveCriteriaSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drive_id", nullable = false)
    private DriveDraft drive;

    @Column(name = "criteria_version", nullable = false)
    private Integer criteriaVersion;

    @Column(name = "eligible_batch", length = 20)
    private String eligibleBatch;

    @Column(name = "eligible_branches", columnDefinition = "TEXT")
    private String eligibleBranches;

    @Column(name = "minimum_cgpa", precision = 4, scale = 2)
    private BigDecimal minimumCgpa;

    @Column(name = "maximum_backlogs")
    private Integer maximumBacklogs;

    @Column(name = "application_deadline")
    private LocalDateTime applicationDeadline;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "published_by", nullable = false)
    private User publishedBy;

    @Column(name = "published_at", nullable = false, updatable = false)
    private LocalDateTime publishedAt;

    protected DriveCriteriaSnapshot() {
    }

    public DriveCriteriaSnapshot(
        DriveDraft drive,
        Integer criteriaVersion,
        String eligibleBatch,
        String eligibleBranches,
        BigDecimal minimumCgpa,
        Integer maximumBacklogs,
        LocalDateTime applicationDeadline,
        User publishedBy
    ) {
        this.drive = drive;
        this.criteriaVersion = criteriaVersion;
        this.eligibleBatch = eligibleBatch;
        this.eligibleBranches = eligibleBranches;
        this.minimumCgpa = minimumCgpa;
        this.maximumBacklogs = maximumBacklogs;
        this.applicationDeadline = applicationDeadline;
        this.publishedBy = publishedBy;
        this.publishedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public DriveDraft getDrive() {
        return drive;
    }

    public Integer getCriteriaVersion() {
        return criteriaVersion;
    }

    public String getEligibleBatch() {
        return eligibleBatch;
    }

    public String getEligibleBranches() {
        return eligibleBranches;
    }

    public BigDecimal getMinimumCgpa() {
        return minimumCgpa;
    }

    public Integer getMaximumBacklogs() {
        return maximumBacklogs;
    }

    public LocalDateTime getApplicationDeadline() {
        return applicationDeadline;
    }

    public User getPublishedBy() {
        return publishedBy;
    }

    public LocalDateTime getPublishedAt() {
        return publishedAt;
    }
}
