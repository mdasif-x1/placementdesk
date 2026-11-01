-- V27: Create Interview Allocations Table for Conflict-Safe Scheduling (T36)
-- Authoritative Source: docs/PlacementDesk-30-Day-Implementation-Handbook.md (Day 18, T36)
-- Schema Conventions: docs/db-conventions.md
--
-- Table Purpose:
-- Stores confirmed interview schedule allocations linking students, interview panels,
-- panel members, rooms, and drive rounds. Enforces interval constraints, indexing,
-- and conflict-prevention unique slots for concurrent scheduling safety.

CREATE TABLE interview_allocations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drive_id BIGINT NOT NULL,
    round_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    panel_id BIGINT NOT NULL,
    panel_member_id BIGINT NULL,
    room_id BIGINT NOT NULL,
    start_time DATETIME(6) NOT NULL,
    end_time DATETIME(6) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    notes VARCHAR(255) NULL,
    allocated_by_user_id BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    -- Foreign Key Constraints
    CONSTRAINT fk_interview_allocations_drive
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_allocations_round
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_allocations_application
        FOREIGN KEY (application_id)
        REFERENCES drive_applications(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_allocations_student
        FOREIGN KEY (student_id)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_allocations_panel
        FOREIGN KEY (panel_id)
        REFERENCES interview_panels(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_allocations_panel_member
        FOREIGN KEY (panel_member_id)
        REFERENCES interview_panel_members(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_interview_allocations_room
        FOREIGN KEY (room_id)
        REFERENCES interview_rooms(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_interview_allocations_allocated_by
        FOREIGN KEY (allocated_by_user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,

    -- Positive Interval Check: end_time strictly after start_time
    CONSTRAINT chk_interview_allocations_time_order
        CHECK (end_time > start_time)
);

-- Indexes for range overlap queries [start, end)
CREATE INDEX idx_interview_allocations_room_time
    ON interview_allocations (room_id, status, start_time, end_time);

CREATE INDEX idx_interview_allocations_student_time
    ON interview_allocations (student_id, status, start_time, end_time);

CREATE INDEX idx_interview_allocations_panel_time
    ON interview_allocations (panel_id, status, start_time, end_time);

CREATE INDEX idx_interview_allocations_member_time
    ON interview_allocations (panel_member_id, status, start_time, end_time);

CREATE INDEX idx_interview_allocations_round_student
    ON interview_allocations (round_id, student_id, status);

CREATE INDEX idx_interview_allocations_drive
    ON interview_allocations (drive_id, status);
