package com.placementdesk.placementdesk_backend.academicVerification.entity;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.shared.entity.BaseEntity;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "academic_records")
@Getter
@Setter
@NoArgsConstructor
public class AcademicRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "student_profile_id",
        nullable = false,
        unique = true
    )
    private StudentProfile studentProfile;

    @Column(name = "tenth_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal tenthPercentage;

    @Column(name = "twelfth_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal twelfthPercentage;

    @Column(name = "diploma_percentage", precision = 5, scale = 2)
    private BigDecimal diplomaPercentage;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal cgpa;

    @Column(name = "backlog_count", nullable = false)
    private Integer backlogCount;

    @Column(name = "gap_years", nullable = false)
    private Integer gapYears;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AcademicVerificationStatus status =
        AcademicVerificationStatus.PENDING_VERIFICATION;

    @Column(name = "submission_version", nullable = false)
    private Long submissionVersion = 1L;

    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion = 0L;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "rejection_reason", length = 1000)
    private String rejectionReason;
}
