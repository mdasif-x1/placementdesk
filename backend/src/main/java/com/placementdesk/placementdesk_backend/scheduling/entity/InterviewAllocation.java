package com.placementdesk.placementdesk_backend.scheduling.entity;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveApplication;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveRound;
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
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Table(name = "interview_allocations")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class InterviewAllocation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drive_id", nullable = false)
    private DriveDraft drive;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private DriveRound round;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private DriveApplication application;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "panel_id", nullable = false)
    private InterviewPanel panel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "panel_member_id")
    private InterviewPanelMember panelMember;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private InterviewRoom room;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime endTime;

    @Column(nullable = false, length = 30)
    private String status = "SCHEDULED";

    @Column(name = "is_published", nullable = false)
    private boolean isPublished = false;

    @Column(name = "schedule_version", nullable = false)
    private int scheduleVersion = 1;

    @Column(name = "generated_by", nullable = false, length = 30)
    private String generatedBy = "MANUAL";

    @Column(name = "proposal_status", nullable = false, length = 30)
    private String proposalStatus = "ACCEPTED";

    @Column(length = 255)
    private String notes;

    @Column(name = "cancellation_reason", length = 255)
    private String cancellationReason;

    @Column(name = "rescheduled_at")
    private LocalDateTime rescheduledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "allocated_by_user_id")
    private User allocatedBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public InterviewAllocation(
        DriveDraft drive,
        DriveRound round,
        DriveApplication application,
        User student,
        InterviewPanel panel,
        InterviewPanelMember panelMember,
        InterviewRoom room,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String notes,
        User allocatedBy
    ) {
        this.drive = drive;
        this.round = round;
        this.application = application;
        this.student = student;
        this.panel = panel;
        this.panelMember = panelMember;
        this.room = room;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = "SCHEDULED";
        this.isPublished = false;
        this.scheduleVersion = 1;
        this.generatedBy = "MANUAL";
        this.proposalStatus = "ACCEPTED";
        this.notes = notes;
        this.allocatedBy = allocatedBy;
    }

    public InterviewAllocation(
        DriveDraft drive,
        DriveRound round,
        DriveApplication application,
        User student,
        InterviewPanel panel,
        InterviewPanelMember panelMember,
        InterviewRoom room,
        LocalDateTime startTime,
        LocalDateTime endTime,
        String status,
        String generatedBy,
        String proposalStatus,
        String notes,
        User allocatedBy
    ) {
        this.drive = drive;
        this.round = round;
        this.application = application;
        this.student = student;
        this.panel = panel;
        this.panelMember = panelMember;
        this.room = room;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status != null ? status : "SCHEDULED";
        this.isPublished = false;
        this.scheduleVersion = 1;
        this.generatedBy = generatedBy != null ? generatedBy : "MANUAL";
        this.proposalStatus = proposalStatus != null ? proposalStatus : "ACCEPTED";
        this.notes = notes;
        this.allocatedBy = allocatedBy;
    }
}
