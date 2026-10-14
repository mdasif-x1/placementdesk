
-- Allow a drive to move beyond DRAFT.
ALTER TABLE drive_drafts
    DROP CHECK chk_drive_drafts_status;

ALTER TABLE drive_drafts
    ADD CONSTRAINT chk_drive_drafts_status
    CHECK (
        status IN (
            'DRAFT',
            'PUBLISHED',
            'CLOSED',
            'IN_PROGRESS',
            'COMPLETED',
            'CANCELLED'
        )
    );

-- Store immutable, versioned eligibility criteria.
CREATE TABLE drive_criteria_snapshots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drive_id BIGINT NOT NULL,
    criteria_version INT NOT NULL,

    eligible_batch VARCHAR(20) NULL,
    eligible_branches TEXT NULL,
    minimum_cgpa DECIMAL(4, 2) NULL,
    maximum_backlogs INT NULL,
    application_deadline DATETIME NULL,

    published_by BIGINT NOT NULL,
    published_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_drive_criteria_version
        UNIQUE (drive_id, criteria_version),

    CONSTRAINT fk_drive_criteria_drive
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id),

    CONSTRAINT fk_drive_criteria_publisher
        FOREIGN KEY (published_by)
        REFERENCES users(id),

    CONSTRAINT chk_drive_criteria_version
        CHECK (criteria_version >= 1),

    CONSTRAINT chk_drive_criteria_minimum_cgpa
        CHECK (
            minimum_cgpa IS NULL
            OR minimum_cgpa BETWEEN 0 AND 10
        ),

    CONSTRAINT chk_drive_criteria_maximum_backlogs
        CHECK (
            maximum_backlogs IS NULL
            OR maximum_backlogs >= 0
        )
);

-- Keep a dedicated audit trail for lifecycle actions.
CREATE TABLE drive_lifecycle_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drive_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,

    event_type VARCHAR(40) NOT NULL,
    from_status VARCHAR(20) NULL,
    to_status VARCHAR(20) NULL,
    reason VARCHAR(500) NULL,

    previous_deadline DATETIME NULL,
    new_deadline DATETIME NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_drive_lifecycle_audit_drive
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id),

    CONSTRAINT fk_drive_lifecycle_audit_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
);
