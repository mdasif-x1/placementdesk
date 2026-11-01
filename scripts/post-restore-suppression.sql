-- ============================================================================
-- PlacementDesk: Post-Restore Job Suppression & Worker Lease Reset (T57)
-- ============================================================================
-- PURPOSE:
-- When a database backup is restored into production or a recovery environment,
-- any in-flight or historical background jobs (email dispatches, interview reminders,
-- round announcements) are potentially stale.
--
-- Running these jobs blindly upon application startup would result in:
--   1. Notification spam (students receiving outdated interview alerts).
--   2. Duplicate email delivery for events that occurred prior to restore.
--   3. Deadlocks from orphaned worker leases ('RUNNING' status with old lock tokens).
--
-- This script safely cleanses the job queue within an atomic transaction:
--   - Terminates orphaned worker leases.
--   - Suppresses stale historical pending jobs.
--   - Resets lock tokens to ensure the fresh worker pool boots cleanly.
-- ============================================================================

START TRANSACTION;

-- Step 1: Identify and terminate orphaned 'RUNNING' worker leases
-- Jobs that were in progress when the backup was captured have no active worker thread.
UPDATE job_queue
SET
    status = 'FAILED',
    locked_until = NULL,
    locked_by = NULL,
    last_error = 'SUPPRESSED_AFTER_DATABASE_RESTORE: Orphaned worker lease cleared during recovery',
    updated_at = CURRENT_TIMESTAMP(6)
WHERE status = 'RUNNING'
   OR locked_until IS NOT NULL;

-- Step 2: Suppress historical 'PENDING' jobs scheduled prior to recovery time
-- Jobs with run_after in the past must not be dispatched post-restore to prevent user spam.
UPDATE job_queue
SET
    status = 'FAILED',
    locked_until = NULL,
    locked_by = NULL,
    last_error = 'SUPPRESSED_AFTER_DATABASE_RESTORE: Stale job suppressed to prevent notification spam',
    updated_at = CURRENT_TIMESTAMP(6)
WHERE status = 'PENDING'
  AND run_after <= CURRENT_TIMESTAMP(6);

-- Step 3: Expire any historical unconsumed password reset tokens
UPDATE password_reset_tokens
SET used_at = CURRENT_TIMESTAMP(6)
WHERE used_at IS NULL
  AND expires_at <= CURRENT_TIMESTAMP(6);

COMMIT;

-- Step 4: Verification Summary Query (Reports post-suppression status distribution)
SELECT
    status,
    COUNT(*) AS total_count,
    SUM(CASE WHEN last_error LIKE 'SUPPRESSED_AFTER_DATABASE_RESTORE%' THEN 1 ELSE 0 END) AS suppressed_count
FROM job_queue
GROUP BY status;
