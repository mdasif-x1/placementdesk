CREATE TABLE drive_applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    drive_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,

    criteria_version INT NOT NULL,
    academic_version BIGINT NOT NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_drive_application_student
        UNIQUE (drive_id, student_id),

    CONSTRAINT fk_drive_application_drive
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id),

    CONSTRAINT fk_drive_application_student
        FOREIGN KEY (student_id)
        REFERENCES users(id),

    CONSTRAINT chk_drive_application_status
        CHECK (
            status IN (
                'SUBMITTED',
                'UNDER_REVIEW',
                'SHORTLISTED',
                'REJECTED',
                'WITHDRAWN'
            )
        ),

    CONSTRAINT chk_drive_application_criteria_version
        CHECK (criteria_version >= 1),

    CONSTRAINT chk_drive_application_academic_version
        CHECK (academic_version >= 1)
);
