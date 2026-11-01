package com.placementdesk.placementdesk_backend.scheduling.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Tracks detected scheduling and live placement-day operational discrepancies (T44).
 * Provides actionable, audited failed-work review for placement officers without mutating academic results.
 */
@Entity
@Table(name = "scheduling_reconciliation_issues")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class SchedulingReconciliationIssue {

    public static final String TYPE_STALE_IN_PROGRESS = "STALE_IN_PROGRESS_SESSION";
    public static final String TYPE_ORPHAN_SESSION = "ORPHAN_SESSION";
    public static final String TYPE_INVALID_PARTICIPANT = "INVALID_PARTICIPANT_SCHEDULE";

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_RESOLVED = "RESOLVED";
    public static final String STATUS_DISMISSED = "DISMISSED";

    public static final String SEVERITY_WARNING = "WARNING";
    public static final String SEVERITY_CRITICAL = "CRITICAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "issue_type", nullable = false, length = 60)
    private String issueType;

    @Column(name = "drive_id")
    private Long driveId;

    @Column(name = "round_id")
    private Long roundId;

    @Column(name = "session_id")
    private Long sessionId;

    @Column(name = "allocation_id")
    private Long allocationId;

    @Column(name = "student_id")
    private Long studentId;

    @Column(name = "severity", nullable = false, length = 20)
    private String severity = SEVERITY_WARNING;

    @Column(name = "status", nullable = false, length = 30)
    private String status = STATUS_OPEN;

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "resolution_action", length = 60)
    private String resolutionAction;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
