-- V18: Enhance drive applications with withdrawal tracking and dedicated audit logs

-- 1. Update check constraint on drive_applications status to support all required lifecycle states
ALTER TABLE drive_applications
    DROP CHECK chk_drive_application_status;

ALTER TABLE drive_applications
    ADD CONSTRAINT chk_drive_application_status
    CHECK (
        status IN (
            'SUBMITTED',
            'UNDER_REVIEW',
            'IN_PROCESS',
            'SHORTLISTED',
            'REJECTED',
            'SELECTED',
            'WITHDRAWN'
        )
    );

-- 2. Add withdrawal tracking and update timestamp columns to drive_applications
ALTER TABLE drive_applications
    ADD COLUMN withdrawal_reason VARCHAR(500) NULL,
    ADD COLUMN withdrawn_at TIMESTAMP NULL,
    ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

-- 3. Create dedicated audit log table for application events (submission, withdrawal, status transitions)
CREATE TABLE drive_application_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    actor_user_id BIGINT NOT NULL,

    event_type VARCHAR(40) NOT NULL,
    from_status VARCHAR(30) NULL,
    to_status VARCHAR(30) NOT NULL,
    reason VARCHAR(500) NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_app_audit_application
        FOREIGN KEY (application_id)
        REFERENCES drive_applications(id),

    CONSTRAINT fk_app_audit_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id),

    INDEX idx_app_audit_application_created
        (application_id, created_at)
);

-- 4. Backfill initial 'APPLIED' audit record for existing applications to preserve timeline continuity
INSERT INTO drive_application_audit_logs (
    application_id,
    actor_user_id,
    event_type,
    from_status,
    to_status,
    reason,
    created_at
)
SELECT
    da.id,
    da.student_id,
    'APPLIED',
    NULL,
    da.status,
    'Application submitted',
    da.applied_at
FROM drive_applications da
WHERE NOT EXISTS (
    SELECT 1 FROM drive_application_audit_logs al WHERE al.application_id = da.id
);
