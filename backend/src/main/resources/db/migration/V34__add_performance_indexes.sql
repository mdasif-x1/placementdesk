-- ============================================================================
-- PlacementDesk — V34: Add High-Impact Performance Indexes
-- ============================================================================
-- Resolves full table scans and filesorts identified via MySQL EXPLAIN profiling
-- across drive discovery, applicant management, student dashboard, scheduling,
-- and placement offer listing.
-- ============================================================================

-- 1. Drive Discovery & Company Lifecycle
CREATE INDEX idx_drive_drafts_status ON drive_drafts(status);
CREATE INDEX idx_drive_drafts_status_deadline ON drive_drafts(status, application_deadline);
CREATE INDEX idx_drive_drafts_company_status ON drive_drafts(company_id, status);

-- 2. Drive Applications (Applicant List, Status Filtering, Applied-At Sorting)
CREATE INDEX idx_drive_apps_drive_status ON drive_applications(drive_id, status);
CREATE INDEX idx_drive_apps_drive_applied ON drive_applications(drive_id, applied_at);
CREATE INDEX idx_drive_apps_student_status ON drive_applications(student_id, status);

-- 3. Users (Role & Approval Status for TPO Queues & Counts)
CREATE INDEX idx_users_role_state ON users(role_id, account_state);
CREATE INDEX idx_users_account_state ON users(account_state);

-- 4. Drive Round Results (Student Results Lookup & Dashboards)
CREATE INDEX idx_round_results_student_status ON drive_round_results(student_id, status);

-- 5. Interview Allocations (Student Calendar Feed & Chronological Upcoming Sessions)
CREATE INDEX idx_allocations_student_start_time ON interview_allocations(student_id, is_published, start_time);

-- 6. Placement Offers (Student Offer Status & TPO Drive Offers)
CREATE INDEX idx_offers_student_status ON placement_offers(student_id, status);
CREATE INDEX idx_offers_drive_status ON placement_offers(drive_id, status);
