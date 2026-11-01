-- V22: Add optimistic lock version to drive_rounds for atomic publication concurrency safety

ALTER TABLE drive_rounds
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
