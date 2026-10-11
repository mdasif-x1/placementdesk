CREATE TABLE academic_records (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    student_profile_id BIGINT NOT NULL,

    tenth_percentage DECIMAL(5, 2) NOT NULL,
    twelfth_percentage DECIMAL(5, 2) NOT NULL,
    diploma_percentage DECIMAL(5, 2) NULL,
    cgpa DECIMAL(4, 2) NOT NULL,
    backlog_count INT NOT NULL DEFAULT 0,
    gap_years INT NOT NULL DEFAULT 0,

    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    submission_version BIGINT NOT NULL DEFAULT 1,
    lock_version BIGINT NOT NULL DEFAULT 0,

    submitted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by BIGINT NULL,
    reviewed_at TIMESTAMP NULL,
    rejection_reason VARCHAR(1000) NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT uq_academic_records_student_profile
        UNIQUE (student_profile_id),

    CONSTRAINT fk_academic_records_student_profile
        FOREIGN KEY (student_profile_id)
        REFERENCES student_profiles(id),

    CONSTRAINT fk_academic_records_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES users(id),

    CONSTRAINT chk_academic_records_status
        CHECK (status IN (
            'PENDING_VERIFICATION',
            'VERIFIED',
            'REJECTED'
        )),

    CONSTRAINT chk_academic_records_tenth
        CHECK (tenth_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_academic_records_twelfth
        CHECK (twelfth_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_academic_records_diploma
        CHECK (
            diploma_percentage IS NULL
            OR diploma_percentage BETWEEN 0 AND 100
        ),

    CONSTRAINT chk_academic_records_cgpa
        CHECK (cgpa BETWEEN 0 AND 10),

    CONSTRAINT chk_academic_records_backlogs
        CHECK (backlog_count >= 0),

    CONSTRAINT chk_academic_records_gaps
        CHECK (gap_years >= 0),

    CONSTRAINT chk_academic_records_rejection_reason
        CHECK (
            status <> 'REJECTED'
            OR (
                rejection_reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(rejection_reason)) > 0
            )
        ),

    CONSTRAINT chk_academic_records_review_metadata
        CHECK (
            status = 'PENDING_VERIFICATION'
            OR (
                reviewed_by IS NOT NULL
                AND reviewed_at IS NOT NULL
            )
        )
);

CREATE INDEX idx_academic_records_status_submitted
    ON academic_records(status, submitted_at);


CREATE TABLE verified_academic_snapshots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    academic_record_id BIGINT NOT NULL,
    submission_version BIGINT NOT NULL,

    tenth_percentage DECIMAL(5, 2) NOT NULL,
    twelfth_percentage DECIMAL(5, 2) NOT NULL,
    diploma_percentage DECIMAL(5, 2) NULL,
    cgpa DECIMAL(4, 2) NOT NULL,
    backlog_count INT NOT NULL,
    gap_years INT NOT NULL,

    verified_by BIGINT NOT NULL,
    verified_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT uq_verified_snapshot_record_submission
        UNIQUE (academic_record_id, submission_version),

    CONSTRAINT fk_verified_snapshot_academic_record
        FOREIGN KEY (academic_record_id)
        REFERENCES academic_records(id),

    CONSTRAINT fk_verified_snapshot_reviewer
        FOREIGN KEY (verified_by)
        REFERENCES users(id),

    CONSTRAINT chk_verified_snapshot_tenth
        CHECK (tenth_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_verified_snapshot_twelfth
        CHECK (twelfth_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_verified_snapshot_diploma
        CHECK (
            diploma_percentage IS NULL
            OR diploma_percentage BETWEEN 0 AND 100
        ),

    CONSTRAINT chk_verified_snapshot_cgpa
        CHECK (cgpa BETWEEN 0 AND 10),

    CONSTRAINT chk_verified_snapshot_backlogs
        CHECK (backlog_count >= 0),

    CONSTRAINT chk_verified_snapshot_gaps
        CHECK (gap_years >= 0)
);

CREATE INDEX idx_verified_snapshots_record_version
    ON verified_academic_snapshots(academic_record_id, submission_version);
