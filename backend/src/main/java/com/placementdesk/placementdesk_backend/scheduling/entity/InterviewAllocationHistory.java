package com.placementdesk.placementdesk_backend.scheduling.entity;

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
@Table(name = "interview_allocation_history")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class InterviewAllocationHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "allocation_id", nullable = false)
    private InterviewAllocation allocation;

    @Column(name = "action_type", nullable = false, length = 30)
    private String actionType; // PUBLISHED, RESCHEDULED, CANCELLED

    @Column(name = "schedule_version", nullable = false)
    private int scheduleVersion;

    @Column(name = "previous_start_time")
    private LocalDateTime previousStartTime;

    @Column(name = "previous_end_time")
    private LocalDateTime previousEndTime;

    @Column(name = "previous_room_id")
    private Long previousRoomId;

    @Column(name = "previous_room_name", length = 100)
    private String previousRoomName;

    @Column(name = "previous_member_id")
    private Long previousMemberId;

    @Column(name = "previous_member_name", length = 100)
    private String previousMemberName;

    @Column(name = "new_start_time")
    private LocalDateTime newStartTime;

    @Column(name = "new_end_time")
    private LocalDateTime newEndTime;

    @Column(name = "new_room_id")
    private Long newRoomId;

    @Column(name = "new_room_name", length = 100)
    private String newRoomName;

    @Column(name = "new_member_id")
    private Long newMemberId;

    @Column(name = "new_member_name", length = 100)
    private String newMemberName;

    @Column(nullable = false, length = 500)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false)
    private User actor;

    @Column(name = "actor_email", length = 150)
    private String actorEmail;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public InterviewAllocationHistory(
        InterviewAllocation allocation,
        String actionType,
        int scheduleVersion,
        LocalDateTime previousStartTime,
        LocalDateTime previousEndTime,
        Long previousRoomId,
        String previousRoomName,
        Long previousMemberId,
        String previousMemberName,
        LocalDateTime newStartTime,
        LocalDateTime newEndTime,
        Long newRoomId,
        String newRoomName,
        Long newMemberId,
        String newMemberName,
        String reason,
        User actor,
        String actorEmail
    ) {
        this.allocation = allocation;
        this.actionType = actionType;
        this.scheduleVersion = scheduleVersion;
        this.previousStartTime = previousStartTime;
        this.previousEndTime = previousEndTime;
        this.previousRoomId = previousRoomId;
        this.previousRoomName = previousRoomName;
        this.previousMemberId = previousMemberId;
        this.previousMemberName = previousMemberName;
        this.newStartTime = newStartTime;
        this.newEndTime = newEndTime;
        this.newRoomId = newRoomId;
        this.newRoomName = newRoomName;
        this.newMemberId = newMemberId;
        this.newMemberName = newMemberName;
        this.reason = reason;
        this.actor = actor;
        this.actorEmail = actorEmail;
    }
}
