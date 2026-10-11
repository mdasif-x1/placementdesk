package com.placementdesk.placementdesk_backend.studentResume.entity;

import com.placementdesk.placementdesk_backend.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "student_resume_selections")
@Getter
@Setter
@NoArgsConstructor
public class StudentResumeSelection extends BaseEntity {

    @Id
    @Column(name = "student_profile_id")
    private Long studentProfileId;

    @Column(name = "resume_version_id", nullable = false)
    private Long resumeVersionId;

    @Column(name = "selected_at", nullable = false)
    private LocalDateTime selectedAt;

    public StudentResumeSelection(
        Long studentProfileId,
        Long resumeVersionId,
        LocalDateTime selectedAt
    ) {
        this.studentProfileId = studentProfileId;
        this.resumeVersionId = resumeVersionId;
        this.selectedAt = selectedAt;
    }
}
