-- V25: Add Result Correction History and Selection Reliability Review Queue

-- 1. Extend drive_round_results with version and correction flag
ALTER TABLE drive_round_results
    ADD COLUMN version INT NOT NULL DEFAULT 1,
    ADD COLUMN is_corrected BOOLEAN NOT NULL DEFAULT FALSE;

-- 2. Create drive_round_result_corrections table for auditable result version history
CREATE TABLE drive_round_result_corrections (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    result_id BIGINT NOT NULL,
    round_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    old_status VARCHAR(30) NOT NULL,
    new_status VARCHAR(30) NOT NULL,
    old_score VARCHAR(50) NULL,
    new_score VARCHAR(50) NULL,
    reason TEXT NOT NULL,
    requested_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_correction_result
        FOREIGN KEY (result_id)
        REFERENCES drive_round_results(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_correction_round
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_correction_student
        FOREIGN KEY (student_id)
        REFERENCES users(id),

    CONSTRAINT fk_correction_requested_by
        FOREIGN KEY (requested_by_user_id)
        REFERENCES users(id)
);

CREATE INDEX idx_result_corrections_result ON drive_round_result_corrections (result_id, created_at);
CREATE INDEX idx_result_corrections_round ON drive_round_result_corrections (round_id, created_at);
CREATE INDEX idx_result_corrections_student ON drive_round_result_corrections (student_id);

-- 3. Create drive_review_work_items for downstream invalidation and reconciliation queue
CREATE TABLE drive_review_work_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drive_id BIGINT NOT NULL,
    round_id BIGINT NULL,
    downstream_round_id BIGINT NULL,
    student_id BIGINT NOT NULL,
    application_id BIGINT NULL,
    issue_type VARCHAR(50) NOT NULL,
    reason TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'REQUIRES_REVIEW',
    resolved_by_user_id BIGINT NULL,
    resolution_notes TEXT NULL,
    resolved_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_review_item_drive
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_review_item_student
        FOREIGN KEY (student_id)
        REFERENCES users(id),

    CONSTRAINT fk_review_item_resolved_by
        FOREIGN KEY (resolved_by_user_id)
        REFERENCES users(id),

    CONSTRAINT chk_review_item_status
        CHECK (status IN ('REQUIRES_REVIEW', 'RESOLVED', 'DISMISSED'))
);

CREATE INDEX idx_review_items_drive_status ON drive_review_work_items (drive_id, status);
CREATE INDEX idx_review_items_student ON drive_review_work_items (student_id);
