-- V21: Create Drive Rounds, Round Results, and Audit Logs for Ordered Placement Rounds

CREATE TABLE drive_rounds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drive_id BIGINT NOT NULL,
    round_sequence INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    round_type VARCHAR(50) NOT NULL,
    description TEXT NULL,
    prerequisite_rule VARCHAR(50) NOT NULL DEFAULT 'QUALIFIED_PREVIOUS_ROUND',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    results_published BOOLEAN NOT NULL DEFAULT FALSE,
    published_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_drive_round_sequence
        UNIQUE (drive_id, round_sequence),

    CONSTRAINT fk_drive_rounds_drive
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_drive_round_sequence
        CHECK (round_sequence >= 1),

    CONSTRAINT chk_drive_round_type
        CHECK (round_type IN (
            'ONLINE_TEST',
            'TECHNICAL_INTERVIEW',
            'HR_INTERVIEW',
            'GROUP_DISCUSSION',
            'APTITUDE_TEST',
            'OTHER'
        )),

    CONSTRAINT chk_drive_round_status
        CHECK (status IN (
            'PENDING',
            'IN_PROGRESS',
            'COMPLETED'
        ))
);

CREATE INDEX idx_drive_rounds_drive_seq ON drive_rounds (drive_id, round_sequence);

CREATE TABLE drive_round_results (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    round_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    score VARCHAR(50) NULL,
    remarks TEXT NULL,
    entered_by_user_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_round_student
        UNIQUE (round_id, student_id),

    CONSTRAINT fk_round_results_round
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_round_results_student
        FOREIGN KEY (student_id)
        REFERENCES users(id),

    CONSTRAINT fk_round_results_entered_by
        FOREIGN KEY (entered_by_user_id)
        REFERENCES users(id),

    CONSTRAINT chk_round_result_status
        CHECK (status IN (
            'PENDING',
            'QUALIFIED',
            'REJECTED',
            'ON_HOLD',
            'ATTENDED',
            'ABSENT'
        ))
);

CREATE INDEX idx_round_results_round_status ON drive_round_results (round_id, status);
CREATE INDEX idx_round_results_student ON drive_round_results (student_id);

CREATE TABLE drive_round_audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    round_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    details TEXT NULL,
    performed_by BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_round_audit_round
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_round_audit_performed_by
        FOREIGN KEY (performed_by)
        REFERENCES users(id)
);

CREATE INDEX idx_round_audit_round ON drive_round_audit_logs (round_id, created_at);
