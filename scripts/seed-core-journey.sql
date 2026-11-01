-- ============================================================================
-- PlacementDesk — T25 Core Student Journey Idempotent Seed Data
-- ============================================================================
-- Demonstrates the verified end-to-end placement journey:
-- 1. TPO and Student accounts (approved, BCrypt hashed passwords)
-- 2. Complete student profiles (branch, batch, skills, phone)
-- 3. Academic records submitted and verified by TPO (CGPA, percentages, zero backlogs)
-- 4. Verified resume versions uploaded and actively selected
-- 5. Approved company and published placement drive with criteria snapshot
-- 6. Eligible student applications submitted
-- 7. Ordered drive rounds (Round 1: Online Assessment, Round 2: Technical Interview)
-- 8. Round 1 results published (Student 1 qualified, Student 2 eliminated)
-- ============================================================================

-- 1. Ensure Roles exist
INSERT INTO roles (id, name)
VALUES (1, 'STUDENT'), (2, 'TPO')
ON DUPLICATE KEY UPDATE name = VALUES(name);

-- 2. Seed Users (Password for all demo accounts: 'Password@123')
-- BCrypt: $2a$10$Y1ZY8A5SleTspoOLJKcjru/OmokhCazYNDxiEuHdnnVvOjbnDWn8.
INSERT INTO users (id, email, password_hash, role_id, account_state, created_at, updated_at)
VALUES 
  (1, 'tpo.demo@placementdesk.edu', '$2a$10$Y1ZY8A5SleTspoOLJKcjru/OmokhCazYNDxiEuHdnnVvOjbnDWn8.', 2, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 'aarav.sharma@placementdesk.edu', '$2a$10$Y1ZY8A5SleTspoOLJKcjru/OmokhCazYNDxiEuHdnnVvOjbnDWn8.', 1, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (3, 'diya.patel@placementdesk.edu', '$2a$10$Y1ZY8A5SleTspoOLJKcjru/OmokhCazYNDxiEuHdnnVvOjbnDWn8.', 1, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE 
  password_hash = VALUES(password_hash),
  account_state = VALUES(account_state),
  updated_at = CURRENT_TIMESTAMP;

-- 3. Seed Student Profiles
INSERT INTO student_profiles (id, user_id, full_name, roll_number, branch, batch, phone_number, skills, profile_state, created_at, updated_at)
VALUES
  (1, 2, 'Aarav Sharma', 'CS2026-001', 'Computer Science', '2026', '+919876543210', '["Java", "Spring Boot", "React", "MySQL", "Docker"]', 'SUBMITTED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 3, 'Diya Patel', 'IT2026-002', 'Information Technology', '2026', '+919876543211', '["Python", "Django", "PostgreSQL", "Cloud Computing"]', 'SUBMITTED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  full_name = VALUES(full_name),
  skills = VALUES(skills),
  profile_state = VALUES(profile_state),
  updated_at = CURRENT_TIMESTAMP;

-- 4. Seed Verified Academic Records
INSERT INTO academic_records (
  id, student_profile_id, tenth_percentage, twelfth_percentage, cgpa, backlog_count, gap_years,
  status, submission_version, lock_version, submitted_at, reviewed_by, reviewed_at, created_at, updated_at
)
VALUES
  (1, 1, 92.50, 89.00, 8.85, 0, 0, 'VERIFIED', 1, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 2, 88.00, 86.50, 8.20, 0, 0, 'VERIFIED', 1, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  status = VALUES(status),
  cgpa = VALUES(cgpa),
  reviewed_by = VALUES(reviewed_by),
  updated_at = CURRENT_TIMESTAMP;

-- 5. Seed Primary Resume Versions and Selections
INSERT INTO student_resume_versions (
  id, student_profile_id, version_number, storage_key, original_file_name,
  content_type, checksum_sha256, size_bytes, uploaded_by, created_at, updated_at
)
VALUES
  (1, 1, 1, 'resumes/demo-aarav-sharma-v1.pdf', 'Aarav_Sharma_Resume.pdf', 'application/pdf', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 1048576, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 2, 1, 'resumes/demo-diya-patel-v1.pdf', 'Diya_Patel_Resume.pdf', 'application/pdf', 'f4c1d553090d2d250b0c05d90070c03538bf52f5750ca45db506002c8963c966', 1048576, 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  original_file_name = VALUES(original_file_name),
  updated_at = CURRENT_TIMESTAMP;

INSERT INTO student_resume_selections (student_profile_id, resume_version_id, selected_at, created_at, updated_at)
VALUES
  (1, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  resume_version_id = VALUES(resume_version_id),
  updated_at = CURRENT_TIMESTAMP;

-- 6. Seed Company
INSERT INTO companies (id, name, website, sector, location, created_at, updated_at)
VALUES
  (1, 'TechCorp Global Innovations', 'https://techcorp.example.com', 'Information Technology', 'Bangalore, India', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  website = VALUES(website),
  updated_at = CURRENT_TIMESTAMP;

-- 7. Seed Published Placement Drive
INSERT INTO drive_drafts (
  id, company_id, title, role, location, package_lpa, eligible_batch, eligible_branches,
  minimum_cgpa, maximum_backlogs, application_deadline, description, status, created_at, updated_at
)
VALUES
  (1, 1, 'Software Development Engineer - 2026', 'SDE-1', 'Bangalore', 14.50, '2026',
   'Computer Science,Information Technology', 7.50, 0, DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 14 DAY),
   'Full-time graduate software engineer role specializing in distributed systems, Spring Boot, and cloud applications.',
   'PUBLISHED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  title = VALUES(title),
  status = VALUES(status),
  updated_at = CURRENT_TIMESTAMP;

-- 8. Seed Drive Eligibility Criteria Snapshot (Version 1)
INSERT INTO drive_criteria_snapshots (
  id, drive_id, criteria_version, eligible_batch, eligible_branches,
  minimum_cgpa, maximum_backlogs, application_deadline, published_by, published_at
)
VALUES
  (1, 1, 1, '2026', 'Computer Science,Information Technology', 7.50, 0, DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 14 DAY), 1, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  criteria_version = VALUES(criteria_version);

-- 9. Seed Submitted Drive Applications
INSERT INTO drive_applications (
  id, drive_id, student_id, criteria_version, academic_version, status, applied_at, updated_at
)
VALUES
  (1, 1, 2, 1, 1, 'SUBMITTED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 1, 3, 1, 1, 'SUBMITTED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  status = VALUES(status),
  updated_at = CURRENT_TIMESTAMP;

-- 10. Seed Application Audit Logs
INSERT INTO drive_application_audit_logs (
  application_id, actor_user_id, event_type, from_status, to_status, reason, created_at
)
SELECT 1, 2, 'APPLIED', NULL, 'SUBMITTED', 'Candidate submitted application with primary resume', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM drive_application_audit_logs WHERE application_id = 1);

INSERT INTO drive_application_audit_logs (
  application_id, actor_user_id, event_type, from_status, to_status, reason, created_at
)
SELECT 2, 3, 'APPLIED', NULL, 'SUBMITTED', 'Candidate submitted application with primary resume', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM drive_application_audit_logs WHERE application_id = 2);

-- 11. Seed Ordered Drive Rounds (Round 1: Online Assessment, Round 2: Technical Interview)
INSERT INTO drive_rounds (
  id, drive_id, round_sequence, name, round_type, description, status, results_published, published_at, created_at, updated_at
)
VALUES
  (1, 1, 1, 'Online Coding Assessment', 'ONLINE_TEST', '90-minute algorithmic and data structure problem solving assessment.', 'COMPLETED', 1, DATE_SUB(CURRENT_TIMESTAMP, INTERVAL 1 DAY), CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 1, 2, 'Technical System Design Interview', 'TECHNICAL_INTERVIEW', 'Live technical coding, debugging, and foundational architecture round.', 'PENDING', 0, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  round_type = VALUES(round_type),
  results_published = VALUES(results_published),
  status = VALUES(status),
  updated_at = CURRENT_TIMESTAMP;

-- 12. Seed Round 1 Results (Student 1 Qualified, Student 2 Rejected)
INSERT INTO drive_round_results (
  id, round_id, student_id, status, remarks, entered_by_user_id, created_at, updated_at
)
VALUES
  (1, 1, 2, 'QUALIFIED', 'Solved both algorithmic problems with O(N) optimal time and space complexity. Clean code and strong modularity.', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  (2, 1, 3, 'REJECTED', 'Passed preliminary test cases for problem 1, but encountered timeout on problem 2 hidden test cases.', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
  status = VALUES(status),
  remarks = VALUES(remarks),
  updated_at = CURRENT_TIMESTAMP;

-- 13. Seed Round Audit Log for Round 1 Publication
INSERT INTO drive_round_audit_logs (
  round_id, action, details, performed_by, created_at
)
SELECT 1, 'RESULTS_PUBLISHED', 'TPO published Round 1 results: 1 student qualified, 1 rejected', 1, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM drive_round_audit_logs WHERE round_id = 1 AND action = 'RESULTS_PUBLISHED');
