-- V23: Create CSV Result Staging Tables for Round Evaluations

CREATE TABLE csv_result_staging_batches (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    round_id BIGINT NOT NULL,
    uploaded_by_user_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    total_rows INT NOT NULL DEFAULT 0,
    valid_rows INT NOT NULL DEFAULT 0,
    invalid_rows INT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'STAGED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_csv_batch_round
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_csv_batch_uploader
        FOREIGN KEY (uploaded_by_user_id)
        REFERENCES users(id),

    CONSTRAINT chk_csv_batch_status
        CHECK (status IN ('STAGED', 'VALIDATED', 'PUBLISHED', 'DISCARDED'))
);

CREATE INDEX idx_csv_batch_round ON csv_result_staging_batches (round_id, created_at);

CREATE TABLE csv_result_staging_rows (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    row_index INT NOT NULL,
    parsed_application_id BIGINT NULL,
    parsed_student_roll VARCHAR(50) NULL,
    parsed_status VARCHAR(30) NULL,
    parsed_note TEXT NULL,
    valid BOOLEAN NOT NULL DEFAULT TRUE,
    error_message VARCHAR(500) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_csv_row_batch
        FOREIGN KEY (batch_id)
        REFERENCES csv_result_staging_batches(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_csv_row_batch ON csv_result_staging_rows (batch_id, row_index);
