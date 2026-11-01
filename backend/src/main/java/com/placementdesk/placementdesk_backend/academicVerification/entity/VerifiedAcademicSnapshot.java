package com.placementdesk.placementdesk_backend.academicVerification.entity;

import com.placementdesk.placementdesk_backend.identity.entity.User;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "verified_academic_snapshots")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VerifiedAcademicSnapshot extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "academic_record_id", nullable = false)
    private AcademicRecord academicRecord;

    @Column(name = "submission_version", nullable = false)
    private Long submissionVersion;

    @Column(name = "tenth_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal tenthPercentage;

    @Column(name = "twelfth_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal twelfthPercentage;

    @Column(name = "diploma_percentage", precision = 5, scale = 2)
    private BigDecimal diplomaPercentage;

    @Column(name = "cgpa", nullable = false, precision = 4, scale = 2)
    private BigDecimal cgpa;

    @Column(name = "backlog_count", nullable = false)
    private Integer backlogCount;

    @Column(name = "gap_years", nullable = false)
    private Integer gapYears;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by", nullable = false)
    private User verifiedBy;

    @Column(name = "verified_at", nullable = false)
    private LocalDateTime verifiedAt;

    public VerifiedAcademicSnapshot(
        AcademicRecord academicRecord,
        User verifiedBy,
        LocalDateTime verifiedAt
    ) {
        this.academicRecord = academicRecord;
        this.submissionVersion = academicRecord.getSubmissionVersion();
        this.tenthPercentage = academicRecord.getTenthPercentage();
        this.twelfthPercentage = academicRecord.getTwelfthPercentage();
        this.diplomaPercentage = academicRecord.getDiplomaPercentage();
        this.cgpa = academicRecord.getCgpa();
        this.backlogCount = academicRecord.getBacklogCount();
        this.gapYears = academicRecord.getGapYears();
        this.verifiedBy = verifiedBy;
        this.verifiedAt = verifiedAt;
    }
}
