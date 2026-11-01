-- Migration V31: Create scheduling reconciliation issues table for failed-work detection and review (T44)
CREATE TABLE scheduling_reconciliation_issues (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    issue_type VARCHAR(60) NOT NULL,
    drive_id BIGINT NULL,
    round_id BIGINT NULL,
    session_id BIGINT NULL,
    allocation_id BIGINT NULL,
    student_id BIGINT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'WARNING',
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    details TEXT NULL,
    resolution_action VARCHAR(60) NULL,
    resolution_notes TEXT NULL,
    resolved_by VARCHAR(100) NULL,
    resolved_at DATETIME(6) NULL,
    correlation_id VARCHAR(100) NULL,
    detected_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    INDEX idx_recon_status (status),
    INDEX idx_recon_type_status (issue_type, status),
    INDEX idx_recon_drive_round (drive_id, round_id),
    INDEX idx_recon_session (session_id),
    INDEX idx_recon_allocation (allocation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
