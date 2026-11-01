-- ============================================================================
-- PlacementDesk — T54 Performance & Load Benchmark Seed Data
-- ============================================================================
-- Deterministically seeds 600+ students, complete profiles, verified academics,
-- active resumes, drive applications, round results, published schedules, and offers.
-- Safe, repeatable, and idempotent via ON DUPLICATE KEY UPDATE / primary keys.
-- ============================================================================

SET SESSION cte_max_recursion_depth = 2000;

-- 1. Ensure Roles
INSERT INTO roles (id, name)
VALUES (1, 'STUDENT'), (2, 'TPO')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 2. Ensure Demo TPO User
INSERT INTO users (id, email, password_hash, role_id, account_state, created_at, updated_at)
VALUES (1, 'tpo.demo@placementdesk.edu', '$2a$10$vI8aWBnW3fID.ZQ4/zo1G.q1lRps.9cGLcZEiGDMVr5yUP1KUOYTa', 2, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE account_state = 'APPROVED';

-- 3. Ensure Demo Company & Published Drive
INSERT INTO companies (id, name, website, sector, location, created_at, updated_at)
VALUES (1, 'TechCorp Global Innovations', 'https://techcorp.example.com', 'Information Technology', 'Bangalore, India', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO drive_drafts (
  id, company_id, title, role, location, package_lpa, eligible_batch, eligible_branches,
  minimum_cgpa, maximum_backlogs, application_deadline, description, status, created_at, updated_at
)
VALUES (
  1, 1, 'Software Development Engineer - 2026', 'SDE-1', 'Bangalore', 14.50, '2026',
  'Computer Science,Information Technology,Electronics,Data Science', 7.00, 0,
  DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 30 DAY),
  'Full-time graduate software engineer role specializing in distributed systems, Spring Boot, and cloud applications.',
  'PUBLISHED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
)
ON DUPLICATE KEY UPDATE status = 'PUBLISHED', application_deadline = DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 30 DAY);

INSERT INTO drive_criteria_snapshots (
  id, drive_id, criteria_version, eligible_batch, eligible_branches,
  minimum_cgpa, maximum_backlogs, application_deadline, published_by, published_at
)
VALUES (
  1, 1, 1, '2026', 'Computer Science,Information Technology,Electronics,Data Science',
  7.00, 0, DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 30 DAY), 1, CURRENT_TIMESTAMP
)
ON DUPLICATE KEY UPDATE criteria_version = VALUES(criteria_version);

-- Ensure Drive Rounds (Round 1: Online Assessment, Round 2: Technical Interview)
INSERT INTO drive_rounds (
  id, drive_id, round_sequence, name, round_type, description, status, results_published, published_at, created_at, updated_at
)
VALUES
  (1, 1, 1, 'Online Coding Assessment', 'ONLINE_TEST', '90-minute algorithmic and data structure problem solving assessment.', 'COMPLETED', 1, DATE_SUB(CURRENT_TIMESTAMP, INTERVAL 1 DAY), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 1, 2, 'Technical System Design Interview', 'TECHNICAL_INTERVIEW', 'Live technical coding and architecture round.', 'IN_PROGRESS', 0, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE name = VALUES(name), status = VALUES(status);

-- Ensure Rooms and Panels
INSERT INTO interview_rooms (id, name, building, location_detail, capacity, is_active, created_at, updated_at)
VALUES 
  (1, 'Room 101-Main', 'Building A', 'Floor 1', 5, 1, NOW(), NOW()),
  (2, 'Room 102-East', 'Building A', 'Floor 1', 5, 1, NOW(), NOW()),
  (3, 'Room 201-West', 'Building B', 'Floor 2', 5, 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE is_active = 1;

INSERT INTO interview_panels (id, drive_id, round_id, name, description, is_active, created_at, updated_at)
VALUES 
  (1, 1, 2, 'Panel Core Tech 1', 'Lead Engineers Panel', 1, NOW(), NOW()),
  (2, 1, 2, 'Panel Core Tech 2', 'Senior Systems Panel', 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE is_active = 1;

-- 4. Seed 600 Student Users (IDs 1001 to 1600)
INSERT INTO users (id, email, password_hash, role_id, account_state, created_at, updated_at)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  CONCAT('perf.student.', id, '@placementdesk.edu'),
  '$2a$10$vI8aWBnW3fID.ZQ4/zo1G.q1lRps.9cGLcZEiGDMVr5yUP1KUOYTa',
  1,
  'APPROVED',
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE account_state = 'APPROVED';

-- 5. Seed 600 Student Profiles (IDs 1001 to 1600)
INSERT INTO student_profiles (id, user_id, full_name, roll_number, branch, batch, phone_number, skills, profile_state, created_at, updated_at)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  id,
  CONCAT('Perf Candidate ', id),
  CONCAT('PERF-2026-', LPAD(id - 1000, 4, '0')),
  ELT(1 + (id % 4), 'Computer Science', 'Information Technology', 'Electronics', 'Data Science'),
  '2026',
  CONCAT('+91987', LPAD(id, 7, '0')),
  'Java, Spring Boot, React, MySQL, System Design, Algorithms',
  'APPROVED',
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE profile_state = 'APPROVED';

-- 6. Seed 600 Verified Academic Records (IDs 1001 to 1600)
INSERT INTO academic_records (
  id, student_profile_id, tenth_percentage, twelfth_percentage, cgpa, backlog_count, gap_years,
  status, submission_version, lock_version, submitted_at, reviewed_by, reviewed_at, created_at, updated_at
)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  id,
  85.00 + (id % 12),
  82.00 + (id % 15),
  7.50 + ((id % 25) / 10.0),
  0,
  0,
  'VERIFIED',
  1,
  1,
  NOW(),
  1,
  NOW(),
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE status = 'VERIFIED';

-- 7. Seed 600 Resume Versions and Selections (IDs 1001 to 1600)
INSERT INTO student_resume_versions (
  id, student_profile_id, version_number, storage_key, original_file_name,
  content_type, checksum_sha256, size_bytes, uploaded_by, created_at, updated_at
)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  id,
  1,
  CONCAT('resumes/perf-candidate-', id, '-v1.pdf'),
  CONCAT('Resume_Perf_', id, '.pdf'),
  'application/pdf',
  SHA2(CONCAT('resume_hash_', id), 256),
  1048576,
  id,
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE original_file_name = VALUES(original_file_name);

INSERT INTO student_resume_selections (student_profile_id, resume_version_id, selected_at, created_at, updated_at)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  id,
  NOW(),
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE resume_version_id = VALUES(resume_version_id);

-- 8. Seed 600 Drive Applications (Drive 1)
INSERT INTO drive_applications (
  id, drive_id, student_id, criteria_version, academic_version, status, applied_at, updated_at
)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  1,
  id,
  1,
  1,
  ELT(1 + (id % 3), 'SUBMITTED', 'SHORTLISTED', 'REJECTED'),
  DATE_SUB(NOW(), INTERVAL (id % 10) DAY),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE status = VALUES(status);

-- 9. Seed 600 Round 1 Results (Online Coding Assessment)
INSERT INTO drive_round_results (
  id, round_id, student_id, status, remarks, entered_by_user_id, created_at, updated_at
)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  1,
  id,
  ELT(1 + (id % 2), 'QUALIFIED', 'REJECTED'),
  'Performance benchmark assessment score recorded.',
  1,
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE status = VALUES(status);

-- 10. Seed 600 Interview Allocations (Round 2)
INSERT INTO interview_allocations (
  id, drive_id, round_id, application_id, student_id, panel_id, room_id,
  start_time, end_time, status, is_published, schedule_version, generated_by, proposal_status, created_at, updated_at
)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  1,
  2,
  id,
  id,
  1 + (id % 2),
  1 + (id % 3),
  DATE_ADD('2026-11-05 09:00:00', INTERVAL (id - 1000) * 15 MINUTE),
  DATE_ADD('2026-11-05 09:15:00', INTERVAL (id - 1000) * 15 MINUTE),
  'SCHEDULED',
  1,
  1,
  'MANUAL',
  'ACCEPTED',
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE status = VALUES(status), is_published = 1;

-- 11. Seed 600 Placement Offers (Drive 1)
INSERT INTO placement_offers (
  id, drive_id, student_id, role_designation, compensation_text, ctc_amount, base_salary, bonus_amount,
  joining_location, tentative_joining_date, offer_category, expires_at, status, version, issued_by_user_id, created_at, updated_at
)
WITH RECURSIVE seq AS (
  SELECT 1001 AS id
  UNION ALL
  SELECT id + 1 FROM seq WHERE id < 1600
)
SELECT 
  id,
  1,
  id,
  'Associate Software Engineer',
  '14.5 LPA Fixed + Performance Bonus',
  1450000.00,
  1200000.00,
  250000.00,
  'Bangalore, India',
  '2026-07-01',
  'REGULAR',
  DATE_ADD(NOW(), INTERVAL 14 DAY),
  ELT(1 + (id % 4), 'ISSUED', 'ACCEPTED', 'REJECTED', 'EXPIRED'),
  1,
  1,
  NOW(),
  NOW()
FROM seq
ON DUPLICATE KEY UPDATE status = VALUES(status);
