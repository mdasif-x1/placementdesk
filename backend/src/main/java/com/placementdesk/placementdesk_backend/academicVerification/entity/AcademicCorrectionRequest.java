package com.placementdesk.placementdesk_backend.academicVerification.entity;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "academic_correction_requests")
@Getter
@Setter
@NoArgsConstructor
public class AcademicCorrectionRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_record_id", nullable = false)
    private AcademicRecord academicRecord;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @Column(name = "base_submission_version", nullable = false)
    private Long baseSubmissionVersion;

    @Column(name = "proposed_tenth_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal proposedTenthPercentage;

    @Column(name = "proposed_twelfth_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal proposedTwelfthPercentage;

    @Column(name = "proposed_diploma_percentage", precision = 5, scale = 2)
    private BigDecimal proposedDiplomaPercentage;

    @Column(name = "proposed_cgpa", nullable = false, precision = 4, scale = 2)
    private BigDecimal proposedCgpa;

    @Column(name = "proposed_backlog_count", nullable = false)
    private Integer proposedBacklogCount;

    @Column(name = "proposed_gap_years", nullable = false)
    private Integer proposedGapYears;

    @Column(name = "correction_reason", nullable = false, length = 1000)
    private String correctionReason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AcademicCorrectionStatus status = AcademicCorrectionStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "decision_reason", length = 1000)
    private String decisionReason;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion = 0L;
}
