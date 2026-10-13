package com.placementdesk.placementdesk_backend.studentProfile.entity;

import com.placementdesk.placementdesk_backend.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

@Entity
@Table(name = "student_projects")
@Getter
@Setter
@NoArgsConstructor
public class StudentProject extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_profile_id", nullable = false)
    private StudentProfile studentProfile;

    @Column(name = "project_name", nullable = false, length = 150)
    private String projectName;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false, length = 500)
    private String technologies;

    @Column(name = "repository_url", length = 500)
    private String repositoryUrl;

    @Column(name = "live_url", length = 500)
    private String liveUrl;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder = 0;
}
