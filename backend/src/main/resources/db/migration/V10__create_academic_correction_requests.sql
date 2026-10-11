CREATE TABLE academic_correction_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    academic_record_id BIGINT NOT NULL,
    requested_by BIGINT NOT NULL,
    base_submission_version BIGINT NOT NULL,

    proposed_tenth_percentage DECIMAL(5, 2) NOT NULL,
    proposed_twelfth_percentage DECIMAL(5, 2) NOT NULL,
    proposed_diploma_percentage DECIMAL(5, 2) NULL,
    proposed_cgpa DECIMAL(4, 2) NOT NULL,
    proposed_backlog_count INT NOT NULL,
    proposed_gap_years INT NOT NULL,

    correction_reason VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_by BIGINT NULL,
    reviewed_at TIMESTAMP NULL,
    decision_reason VARCHAR(1000) NULL,
    lock_version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(255) NULL,
    updated_by VARCHAR(255) NULL,

    CONSTRAINT fk_academic_correction_record
        FOREIGN KEY (academic_record_id)
        REFERENCES academic_records(id),

    CONSTRAINT fk_academic_correction_base_snapshot
        FOREIGN KEY (academic_record_id, base_submission_version)
        REFERENCES verified_academic_snapshots(
            academic_record_id,
            submission_version
        ),

    CONSTRAINT fk_academic_correction_requester
        FOREIGN KEY (requested_by)
        REFERENCES users(id),

    CONSTRAINT fk_academic_correction_reviewer
        FOREIGN KEY (reviewed_by)
        REFERENCES users(id),

    CONSTRAINT chk_academic_correction_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),

    CONSTRAINT chk_academic_correction_tenth
        CHECK (proposed_tenth_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_academic_correction_twelfth
        CHECK (proposed_twelfth_percentage BETWEEN 0 AND 100),

    CONSTRAINT chk_academic_correction_diploma
        CHECK (
            proposed_diploma_percentage IS NULL
            OR proposed_diploma_percentage BETWEEN 0 AND 100
        ),

    CONSTRAINT chk_academic_correction_cgpa
        CHECK (proposed_cgpa BETWEEN 0 AND 10),

    CONSTRAINT chk_academic_correction_backlogs
        CHECK (proposed_backlog_count >= 0),

    CONSTRAINT chk_academic_correction_gaps
        CHECK (proposed_gap_years >= 0),

    CONSTRAINT chk_academic_correction_base_version
        CHECK (base_submission_version > 0),

    CONSTRAINT chk_academic_correction_reason
        CHECK (CHAR_LENGTH(TRIM(correction_reason)) > 0),

    CONSTRAINT chk_academic_correction_review_metadata
        CHECK (
            (
                status = 'PENDING'
                AND reviewed_by IS NULL
                AND reviewed_at IS NULL
            )
            OR
            (
                status IN ('APPROVED', 'REJECTED')
                AND reviewed_by IS NOT NULL
                AND reviewed_at IS NOT NULL
            )
        ),

    CONSTRAINT chk_academic_correction_rejection_reason
        CHECK (
            status <> 'REJECTED'
            OR (
                decision_reason IS NOT NULL
                AND CHAR_LENGTH(TRIM(decision_reason)) > 0
            )
        )
);

CREATE INDEX idx_academic_correction_status_created
    ON academic_correction_requests(status, created_at);

CREATE INDEX idx_academic_correction_record_history
    ON academic_correction_requests(academic_record_id, created_at);
