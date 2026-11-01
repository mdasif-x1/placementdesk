package com.placementdesk.placementdesk_backend.notification.entity;

import com.placementdesk.placementdesk_backend.companyDrive.entity.DriveDraft;
import com.placementdesk.placementdesk_backend.identity.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
    name = "announcements",
    indexes = {
        @Index(name = "idx_announcements_audience", columnList = "target_audience"),
        @Index(name = "idx_announcements_created_at", columnList = "created_at")
    }
)
@Getter
@Setter
public class Announcement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String message;

    @Column(name = "target_audience", nullable = false, length = 20)
    private String targetAudience; // ALL, BRANCH, BATCH, DRIVE

    @Column(name = "target_branch", length = 100)
    private String targetBranch;

    @Column(name = "target_batch", length = 20)
    private String targetBatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_drive_id")
    private DriveDraft targetDrive;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Announcement() {
    }

    public Announcement(String title, String message, String targetAudience, User createdBy) {
        this.title = title;
        this.message = message;
        this.targetAudience = targetAudience;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
