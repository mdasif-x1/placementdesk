package com.placementdesk.placementdesk_backend.companyDrive.entity;

import com.placementdesk.placementdesk_backend.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "drive_drafts")
@Getter
@Setter
@NoArgsConstructor
public class DriveDraft extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(length = 200)
    private String title;

    @Column(length = 150)
    private String role;

    @Column(length = 200)
    private String location;

    @Column(name = "package_lpa", precision = 8, scale = 2)
    private BigDecimal packageLpa;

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

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "attachment_url", length = 1000)
    private String attachmentUrl;

    @Column(nullable = false, length = 20)
    private String status = "DRAFT";
}
