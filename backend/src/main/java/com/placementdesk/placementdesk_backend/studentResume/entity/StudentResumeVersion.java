package com.placementdesk.placementdesk_backend.studentResume.entity;

import com.placementdesk.placementdesk_backend.identity.entity.User;
import com.placementdesk.placementdesk_backend.shared.entity.BaseEntity;
import com.placementdesk.placementdesk_backend.studentProfile.entity.StudentProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Table(name = "student_resume_versions")
@Immutable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudentResumeVersion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_profile_id", nullable = false)
    private StudentProfile studentProfile;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "storage_key", nullable = false, unique = true, length = 500)
    private String storageKey;

    @Column(name = "original_file_name", nullable = false, length = 255)
    private String originalFileName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(name = "checksum_sha256", nullable = false, length = 64)
    private String checksumSha256;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "uploaded_by", nullable = false)
    private User uploadedBy;

    public StudentResumeVersion(
        StudentProfile studentProfile,
        Integer versionNumber,
        String storageKey,
        String originalFileName,
        String checksumSha256,
        Long sizeBytes,
        User uploadedBy
    ) {
        this.studentProfile = studentProfile;
        this.versionNumber = versionNumber;
        this.storageKey = storageKey;
        this.originalFileName = originalFileName;
        this.contentType = "application/pdf";
        this.checksumSha256 = checksumSha256;
        this.sizeBytes = sizeBytes;
        this.uploadedBy = uploadedBy;
    }
}
