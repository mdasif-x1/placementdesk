-- V29: Create Published Schedule Versions, Acknowledgements, and Allocation History (Day 20, T39 + T40)
-- Authoritative Source: docs/PlacementDesk-30-Day-Implementation-Handbook.md (Day 20: Rescheduling aur student schedule experience)
-- Schema Conventions: docs/db-conventions.md

-- 1. Table: published_schedule_versions (T39)
CREATE TABLE published_schedule_versions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    round_id BIGINT NOT NULL,
    schedule_version INT NOT NULL,
    published_by_user_id BIGINT NOT NULL,
    published_at DATETIME(6) NOT NULL,
    total_allocations INT NOT NULL DEFAULT 0,
    notes VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_published_schedule_versions_round
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_published_schedule_versions_published_by
        FOREIGN KEY (published_by_user_id)
        REFERENCES users(id),

    CONSTRAINT uq_published_schedule_versions_round_version
        UNIQUE (round_id, schedule_version)
);

CREATE INDEX idx_published_schedule_versions_round
    ON published_schedule_versions (round_id, schedule_version);

-- 2. Table: schedule_acknowledgements (T39)
CREATE TABLE schedule_acknowledgements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    allocation_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    schedule_version INT NOT NULL,
    acknowledged_at DATETIME(6) NOT NULL,
    ip_address VARCHAR(45) NULL,
    user_agent VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_schedule_acknowledgements_allocation
        FOREIGN KEY (allocation_id)
        REFERENCES interview_allocations(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_schedule_acknowledgements_student
        FOREIGN KEY (student_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT uq_schedule_acknowledgements_student_version
        UNIQUE (student_id, allocation_id, schedule_version)
);

CREATE INDEX idx_schedule_acknowledgements_student_version
    ON schedule_acknowledgements (student_id, schedule_version);

CREATE INDEX idx_schedule_acknowledgements_allocation_version
    ON schedule_acknowledgements (allocation_id, schedule_version);

-- 3. Table: interview_allocation_history (T40)
CREATE TABLE interview_allocation_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    allocation_id BIGINT NOT NULL,
    action_type VARCHAR(30) NOT NULL,
    schedule_version INT NOT NULL,
    previous_start_time DATETIME(6) NULL,
    previous_end_time DATETIME(6) NULL,
    previous_room_id BIGINT NULL,
    previous_room_name VARCHAR(100) NULL,
    previous_member_id BIGINT NULL,
    previous_member_name VARCHAR(100) NULL,
    new_start_time DATETIME(6) NULL,
    new_end_time DATETIME(6) NULL,
    new_room_id BIGINT NULL,
    new_room_name VARCHAR(100) NULL,
    new_member_id BIGINT NULL,
    new_member_name VARCHAR(100) NULL,
    reason VARCHAR(500) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(150) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_interview_allocation_history_allocation
        FOREIGN KEY (allocation_id)
        REFERENCES interview_allocations(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_allocation_history_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
);

CREATE INDEX idx_interview_allocation_history_allocation
    ON interview_allocation_history (allocation_id, created_at);

-- 4. Alter table interview_allocations: add fast columns for cancellation reason and reschedule timestamp (T40)
ALTER TABLE interview_allocations
    ADD COLUMN cancellation_reason VARCHAR(255) NULL,
    ADD COLUMN rescheduled_at DATETIME(6) NULL;
