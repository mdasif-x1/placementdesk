-- V24: Update CSV Result Staging Lifecycle Statuses and Concurrency Token

-- Migrate any existing staging batch rows to the new status domain
UPDATE csv_result_staging_batches
SET status = 'READY'
WHERE status = 'VALIDATED' OR (status = 'STAGED' AND invalid_rows = 0);

UPDATE csv_result_staging_batches
SET status = 'VALIDATED_WITH_ERRORS'
WHERE status = 'STAGED' AND invalid_rows > 0;

-- Drop previous check constraint and add updated lifecycle statuses check constraint
ALTER TABLE csv_result_staging_batches
DROP CHECK chk_csv_batch_status;

ALTER TABLE csv_result_staging_batches
ADD CONSTRAINT chk_csv_batch_status
CHECK (status IN ('UPLOADED', 'VALIDATED_WITH_ERRORS', 'READY', 'EXPIRED', 'PUBLISHED'));

-- Add version column for optimistic locking / concurrency token
ALTER TABLE csv_result_staging_batches
ADD COLUMN version INT NOT NULL DEFAULT 0;
