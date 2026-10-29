package com.placementdesk.placementdesk_backend.scheduling.entity;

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
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Table(
    name = "published_schedule_versions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_published_schedule_versions_round_version",
            columnNames = {"round_id", "schedule_version"}
        )
    }
)
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class PublishedScheduleVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "round_id", nullable = false)
    private DriveRound round;

    @Column(name = "schedule_version", nullable = false)
    private int scheduleVersion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "published_by_user_id", nullable = false)
    private User publishedBy;

    @Column(name = "published_at", nullable = false)
    private LocalDateTime publishedAt;

    @Column(name = "total_allocations", nullable = false)
    private int totalAllocations = 0;

    @Column(length = 255)
    private String notes;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public PublishedScheduleVersion(
        DriveRound round,
        int scheduleVersion,
        User publishedBy,
        LocalDateTime publishedAt,
        int totalAllocations,
        String notes
    ) {
        this.round = round;
        this.scheduleVersion = scheduleVersion;
        this.publishedBy = publishedBy;
        this.publishedAt = publishedAt;
        this.totalAllocations = totalAllocations;
        this.notes = notes;
    }
}
