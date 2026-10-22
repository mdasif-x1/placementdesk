package com.placementdesk.placementdesk_backend.companyDrive.entity;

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
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "drive_round_result_corrections")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class DriveRoundResultCorrection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "result_id", nullable = false)
    private DriveRoundResult result;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private DriveRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "old_status", nullable = false, length = 30)
    private String oldStatus;

    @Column(name = "new_status", nullable = false, length = 30)
    private String newStatus;

    @Column(name = "old_score", length = 50)
    private String oldScore;

    @Column(name = "new_score", length = 50)
    private String newScore;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_user_id", nullable = false)
    private User requestedBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public DriveRoundResultCorrection(
        DriveRoundResult result,
        DriveRound round,
        User student,
        Integer versionNumber,
        String oldStatus,
        String newStatus,
        String oldScore,
        String newScore,
        String reason,
        User requestedBy
    ) {
        this.result = result;
        this.round = round;
        this.student = student;
        this.versionNumber = versionNumber;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.oldScore = oldScore;
        this.newScore = newScore;
        this.reason = reason;
        this.requestedBy = requestedBy;
    }
}
