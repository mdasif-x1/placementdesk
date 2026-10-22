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
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "drive_round_results",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_round_student",
            columnNames = {"round_id", "student_id"}
        )
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
public class DriveRoundResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private DriveRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(nullable = false, length = 30)
    private String status = "PENDING"; // PENDING, QUALIFIED, REJECTED, ON_HOLD, ATTENDED, ABSENT

    @Column(length = 50)
    private String score;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "entered_by_user_id")
    private User enteredBy;

    @jakarta.persistence.Version
    @Column(nullable = false)
    private Integer version = 1;

    @Column(name = "is_corrected", nullable = false)
    private boolean isCorrected = false;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public DriveRoundResult() {
    }

    public DriveRoundResult(
        DriveRound round,
        User student,
        String status,
        String score,
        String remarks,
        User enteredBy
    ) {
        this.round = round;
        this.student = student;
        this.status = status != null ? status : "PENDING";
        this.score = score;
        this.remarks = remarks;
        this.enteredBy = enteredBy;
    }
}
