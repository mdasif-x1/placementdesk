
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
import java.time.LocalDateTime;

@Entity
@Table(name = "drive_lifecycle_audit_logs")
public class DriveLifecycleAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drive_id", nullable = false)
    private DriveDraft drive;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private User actor;

    @Column(name = "event_type", nullable = false, length = 40)
    private String eventType;

    @Column(name = "from_status", length = 20)
    private String fromStatus;

    @Column(name = "to_status", length = 20)
    private String toStatus;

    @Column(name = "reason", length = 500)
    private String reason;

    @Column(name = "previous_deadline")
    private LocalDateTime previousDeadline;

    @Column(name = "new_deadline")
    private LocalDateTime newDeadline;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected DriveLifecycleAuditLog() {
    }

    public DriveLifecycleAuditLog(
        DriveDraft drive,
        User actor,
        String eventType,
        String fromStatus,
        String toStatus,
        String reason,
        LocalDateTime previousDeadline,
        LocalDateTime newDeadline
    ) {
        this.drive = drive;
        this.actor = actor;
        this.eventType = eventType;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.reason = reason;
        this.previousDeadline = previousDeadline;
        this.newDeadline = newDeadline;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public DriveDraft getDrive() {
        return drive;
    }

    public User getActor() {
        return actor;
    }

    public String getEventType() {
        return eventType;
    }

    public String getFromStatus() {
        return fromStatus;
    }

    public String getToStatus() {
        return toStatus;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getPreviousDeadline() {
        return previousDeadline;
    }

    public LocalDateTime getNewDeadline() {
        return newDeadline;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
