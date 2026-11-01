-- V28: Add Draft Versioning and Deterministic Proposal Fields to Interview Allocations (Day 19, T37 + T38)
-- Authoritative Source: docs/PlacementDesk-30-Day-Implementation-Handbook.md (Day 19: Schedule generation aur publication)
-- Schema Conventions: docs/db-conventions.md

ALTER TABLE interview_allocations
    ADD COLUMN is_published BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN schedule_version INT NOT NULL DEFAULT 1,
    ADD COLUMN generated_by VARCHAR(30) NOT NULL DEFAULT 'MANUAL',
    ADD COLUMN proposal_status VARCHAR(30) NOT NULL DEFAULT 'ACCEPTED';

CREATE INDEX idx_allocations_round_published ON interview_allocations (round_id, is_published, status);
CREATE INDEX idx_allocations_student_published ON interview_allocations (student_id, is_published, status);
CREATE INDEX idx_allocations_proposal ON interview_allocations (round_id, proposal_status);
