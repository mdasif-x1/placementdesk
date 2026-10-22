-- V26: Create Scheduling Resources (Panels, Panel Members, Rooms, Availability Slots) for T35
-- Authoritative Source: docs/PlacementDesk-30-Day-Implementation-Handbook.md (Day 18, T35)
-- Schema Conventions: docs/db-conventions.md
-- 
-- Table Naming Decision:
-- The handbook specifies `panel`, `panel_member`, `room`, and `availability_slot`.
-- To conform with PlacementDesk modular monolith conventions (e.g. `drive_rounds`,
-- `drive_round_results`, `academic_verification_records`, `student_resume_versions`),
-- these tables use the domain-scoped prefix `interview_` (`interview_rooms`,
-- `interview_panels`, `interview_panel_members`, `interview_availability_slots`).
-- This avoids SQL reserved keyword conflicts and prevents collision with potential
-- future non-interview rooms or administrative panels.

-- 1. Interview Rooms / Locations
CREATE TABLE interview_rooms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    building VARCHAR(100) NULL,
    location_detail VARCHAR(255) NULL,
    capacity INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT uq_interview_rooms_name
        UNIQUE (name),

    CONSTRAINT chk_interview_rooms_capacity
        CHECK (capacity >= 1)
);

CREATE INDEX idx_interview_rooms_active ON interview_rooms (is_active);

-- 2. Interview Panels
CREATE TABLE interview_panels (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    drive_id BIGINT NULL,
    round_id BIGINT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_interview_panels_drive_drafts
        FOREIGN KEY (drive_id)
        REFERENCES drive_drafts(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_interview_panels_drive_rounds
        FOREIGN KEY (round_id)
        REFERENCES drive_rounds(id)
        ON DELETE SET NULL
);

CREATE INDEX idx_interview_panels_drive ON interview_panels (drive_id, is_active);
CREATE INDEX idx_interview_panels_round ON interview_panels (round_id, is_active);

-- 3. Interview Panel Members
CREATE TABLE interview_panel_members (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    panel_id BIGINT NOT NULL,
    user_id BIGINT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    phone VARCHAR(30) NULL,
    role_title VARCHAR(100) NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_interview_panel_members_interview_panels
        FOREIGN KEY (panel_id)
        REFERENCES interview_panels(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_interview_panel_members_users
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT uq_interview_panel_members_panel_email
        UNIQUE (panel_id, email)
);

CREATE INDEX idx_interview_panel_members_panel ON interview_panel_members (panel_id, is_active);
CREATE INDEX idx_interview_panel_members_email ON interview_panel_members (email);

-- 4. Panel Member Availability Slots
-- Campus-Local Time Semantics:
-- `start_time` and `end_time` use `DATETIME(6)` representing wall-clock campus schedule
-- without implicit session time zone conversions (matching Java `LocalDateTime`).
-- Audit timestamps (`created_at`, `updated_at`) remain `TIMESTAMP` per db conventions.
-- Overlap Rule Note:
-- MySQL lacks GiST temporal exclusion constraints; `chk_interview_availability_slots_time_order`
-- strictly validates positive interval duration (end_time > start_time). Multi-row interval
-- overlap validation is enforced at the service layer (`SchedulingResourceService`) prior to persistence.
CREATE TABLE interview_availability_slots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    panel_member_id BIGINT NOT NULL,
    start_time DATETIME(6) NOT NULL,
    end_time DATETIME(6) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    notes VARCHAR(255) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT fk_interview_availability_slots_panel_member
        FOREIGN KEY (panel_member_id)
        REFERENCES interview_panel_members(id)
        ON DELETE CASCADE,

    CONSTRAINT chk_interview_availability_slots_time_order
        CHECK (end_time > start_time)
);

CREATE INDEX idx_interview_availability_slots_member_time
    ON interview_availability_slots (panel_member_id, is_active, start_time, end_time);
