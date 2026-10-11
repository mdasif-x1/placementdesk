CREATE TABLE student_resume_versions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_profile_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    storage_key VARCHAR(500) NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL DEFAULT 'application/pdf',
    checksum_sha256 CHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    uploaded_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT uq_resume_profile_version
        UNIQUE (student_profile_id, version_number),

    CONSTRAINT uq_resume_storage_key
        UNIQUE (storage_key),

    CONSTRAINT uq_resume_profile_id_id
        UNIQUE (student_profile_id, id),

    CONSTRAINT fk_resume_version_student_profile
        FOREIGN KEY (student_profile_id)
        REFERENCES student_profiles(id),

    CONSTRAINT fk_resume_version_uploader
        FOREIGN KEY (uploaded_by)
        REFERENCES users(id),

    CONSTRAINT chk_resume_version_positive
        CHECK (version_number > 0),

    CONSTRAINT chk_resume_content_type_pdf
        CHECK (content_type = 'application/pdf'),

    CONSTRAINT chk_resume_size
        CHECK (size_bytes BETWEEN 1 AND 5242880)
);

CREATE INDEX idx_resume_versions_profile_created
    ON student_resume_versions(student_profile_id, created_at);

CREATE TABLE student_resume_selections (
    student_profile_id BIGINT PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    selected_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT fk_resume_selection_student_profile
        FOREIGN KEY (student_profile_id)
        REFERENCES student_profiles(id),

    CONSTRAINT fk_resume_selection_owned_version
        FOREIGN KEY (student_profile_id, resume_version_id)
        REFERENCES student_resume_versions(student_profile_id, id)
);

CREATE INDEX idx_resume_selection_version
    ON student_resume_selections(resume_version_id);
