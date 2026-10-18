# PlacementDesk — Current State

**Last Updated:** October 18, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Days 1 through 12 Audit, Implementation, and Verification<br/>
**Next Target (Handbook):** Day 13 — T25 (Core journey checkpoint and data consistency review) + T26 (Ordered rounds and prerequisites)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 12 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 11 (T21 & T22):**
  - **T21 (Application Tracking & Withdrawal):** Student application tracking, audit-backed chronological status timeline, irreversible withdrawal within allowed window (drive `PUBLISHED` or `IN_PROGRESS`, strictly before application deadline, application in `SUBMITTED` status, reason up to 500 chars), duplicate reapplication permanently blocked via DB unique constraint.
  - **T22 (Applicant Management & Safe CSV Export):** TPO applicant review dashboard with multi-criteria filtering (branch, status, search, and 7-option eligibility compliance filter without DB migration), deterministic sorting and pagination (`ORDER BY appliedAt DESC, id DESC`), batch prefetching avoiding N+1 queries, Apache Commons CSV 1.14.0 export with numeric `Student ID` at column index 4, spreadsheet formula injection protection (`=`, `+`, `-`, `@`, `\t`, `\r` neutralized with leading `'`), proper RFC 4180 quoting, and sensitive credential exclusion.
* **Day 12 (T23 & T24):**
  - **T23 (Durable Background Jobs):** Generic database-backed queue table `job_queue` (Flyway `V19__create_job_queue_table.sql`), atomic leased worker claims with worker token and expiration timestamp, bounded exponential backoff (`baseBackoff * 2^(attempts-1)` capped at 900s), crashed-worker lease reaper, external I/O execution strictly outside DB transaction boundaries, transaction-synchronized `enqueueAfterCommit()`, handlers for `EMAIL` (SMTP via local Mailpit), `REMINDER` (stale/cancelled drive suppression), and `CLEANUP` (placeholder), and TPO failed jobs dashboard API (`GET /api/tpo/jobs/failed`) omitting sensitive credentials.
  - **T24 (Notifications and Announcements):** Targeted announcement and in-app notification subsystem (Flyway `V20__create_notifications_and_announcements.sql`), multi-audience filtering (`ALL`, `BRANCH`, `BATCH`, and `DRIVE` targeting non-withdrawn applicants), full notification lifecycle (`ACCEPTED -> DELIVERED -> READ -> ACKNOWLEDGED`) with distinct read and acknowledge actions, cross-student modification protection throwing `AccessDeniedException` mapped to HTTP 403 Forbidden via `GlobalExceptionHandler`, student Notification Center drawer in `AppShell` with unread count badge, and dedicated TPO announcement authoring and history management UI (`/tpo/announcements`).

---

## 2. Day-by-Day Milestone Summary (Days 1–12)

- **Day 1 — T01 + T02:** Project scope freeze, modular monolith architecture contract ([docs/adr/0001-architecture.md](file:///c:/Users/MD%20ASIF/Projects/placementdesk/docs/adr/0001-architecture.md)), non-goals (no CTC blocking, no microservices/Kafka/Redis), workspace bootstrap (Java 21, Spring Boot, React 19 + Vite, EditorConfig).
- **Day 2 — T03 + T04:** Database foundation ([docker-compose.yml](file:///c:/Users/MD%20ASIF/Projects/placementdesk/docker-compose.yml), MySQL 8.4 on port 3307, Mailpit, Flyway V1–V3 migrations, JPA BaseEntity auditing, [docs/db-conventions.md](file:///c:/Users/MD%20ASIF/Projects/placementdesk/docs/db-conventions.md)), responsive UI shell ([src/components/AppShell](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/components/AppShell), tokens, responsive layout across mobile/tablet/desktop).
- **Day 3 — T05 + T06:** CI validation workflow ([.github/workflows/ci.yml](file:///c:/Users/MD%20ASIF/Projects/placementdesk/.github/workflows/ci.yml)), Actuator health/readiness probes, springdoc OpenAPI (`/swagger-ui/index.html`), Docker Compose local dev stack.
- **Day 4 — T07 + T08:** Student registration with validation ([RegisterRequest.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/identity/dto/RegisterRequest.java), BCrypt password hashing, pending approval default), Spring Session JDBC ([V4__add_spring_session_tables.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V4__add_spring_session_tables.sql)), session login/logout (`/api/auth/login`, `/api/auth/logout`, `/api/auth/me`), React router route protection ([ProtectedRoute.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/components/ProtectedRoute/ProtectedRoute.jsx)).
- **Day 5 — T09 + T10:** Out-of-band profile-controlled TPO bootstrap ([TpoBootstrapRunner.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/identity/bootstrap/TpoBootstrapRunner.java)), TPO account administration queue, student approval/deactivation/reactivation with mandatory audited reasons ([V5__add_account_audit_logs.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V5__add_account_audit_logs.sql)), active session revocation on deactivation ([SessionRevocationService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/identity/service/SessionRevocationService.java)), secure SHA-256 password reset ([V6__add_password_reset_tokens.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V6__add_password_reset_tokens.sql), [V7__add_email_jobs.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V7__add_email_jobs.sql), [ResetPasswordPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/ResetPasswordPage.jsx)).
- **Day 6 — T11 + T12:** Student profile onboarding ([V8__extend_student_profiles_for_onboarding.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V8__extend_student_profiles_for_onboarding.sql), draft save & final submit, server-computed completeness checklist, [StudentProfilePage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentProfilePage.jsx)), academic record verification ([V9__create_academic_verification_tables.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V9__create_academic_verification_tables.sql), student academic submission [StudentAcademicPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentAcademicPage.jsx), TPO verification queue [TpoAcademicVerificationPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoAcademicVerificationPage.jsx), immutable verified academic snapshots).
- **Day 7 — T13 + T14:** Academic correction requests ([V10__create_academic_correction_requests.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V10__create_academic_correction_requests.sql), student request form [StudentAcademicCorrectionPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentAcademicCorrectionPage.jsx), TPO review [TpoAcademicCorrectionPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoAcademicCorrectionPage.jsx), atomic snapshot version increment on approval, existing verified data unchanged while pending), private versioned resume storage ([V11__create_student_resume_tables.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V11__create_student_resume_tables.sql), Supabase storage integration with signed URLs, active resume selection, [StudentResumesPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentResumesPage.jsx)).
- **Day 8 — T15 + T16:** Profile experience sections ([V12__add_student_profile_experience_sections.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V12__add_student_profile_experience_sections.sql), projects, internships, certifications, skill tags), student dashboard completeness score ([Dashboard.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/Dashboard.jsx)), TPO 360-degree student detail view ([TpoStudentAdminPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoStudentAdminPage.jsx)), company administration ([V13__create_companies.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V13__create_companies.sql), [TpoCompanyAdminPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoCompanyAdminPage.jsx)), drive draft creation & management ([V14__create_drive_drafts.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V14__create_drive_drafts.sql), [TpoDriveDraftsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoDriveDraftsPage.jsx), criteria & deadline validation).
- **Day 9 — T17 + T18:** Audited drive lifecycle ([V15__add_drive_lifecycle_and_criteria_snapshots.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V15__add_drive_lifecycle_and_criteria_snapshots.sql), state machine: DRAFT, PUBLISHED, CLOSED, IN_PROGRESS, COMPLETED, CANCELLED, criteria snapshot freezing on publish, mandatory audit reasons for close/cancel, audited deadline extensions), explainable eligibility engine ([DriveEligibilityService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/DriveEligibilityService.java), preview endpoint `/api/student/drives/{id}/eligibility`, reason codes, fix links in frontend).
- **Day 10 — T19 + T20:** Student drive discovery ([StudentDriveListingService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/StudentDriveListingService.java), [DriveEligibilityController.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/controller/DriveEligibilityController.java), [StudentDrivesPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentDrivesPage.jsx), responsive filter/search/pagination controls, URL query param retention, skeleton loader), atomic drive applications ([V16__create_drive_applications.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V16__create_drive_applications.sql), [V17__add_resume_version_to_drive_applications.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V17__add_resume_version_to_drive_applications.sql), [DriveApplicationService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/DriveApplicationService.java), atomic `@Transactional` boundary, submission-time eligibility/deadline recheck, duplicate submission rejection via DB unique constraint `uq_drive_application_student`, point-in-time snapshotting of criteria version, academic version, and active resume version, double-click protection, and structured application receipt card).
- **Day 11 — T21 + T22:** Application tracking and audited withdrawal ([V18__enhance_drive_applications_and_add_audit_logs.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V18__enhance_drive_applications_and_add_audit_logs.sql), [StudentApplicationsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentApplicationsPage.jsx), timeline drawer, withdrawal modal) and applicant management with safe CSV export ([TpoApplicantsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoApplicantsPage.jsx), formula injection sanitization).
- **Day 12 — T23 + T24:**
  - **T23:** Durable background jobs queue ([V19__create_job_queue_table.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V19__create_job_queue_table.sql), [JobQueue.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/entity/JobQueue.java), [JobQueueRepository.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/repository/JobQueueRepository.java), [DurableJobRunner.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/service/DurableJobRunner.java), atomic leased worker claims, capped backoff, lease reaper, non-transactional external I/O execution, [JobQueueService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/service/JobQueueService.java) after-commit synchronization, handlers for `EMAIL`, `REMINDER`, and `CLEANUP`, [FailedJobsController.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/controller/FailedJobsController.java) `/api/tpo/jobs/failed`).
  - **T24:** In-app notifications and targeted announcements ([V20__create_notifications_and_announcements.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V20__create_notifications_and_announcements.sql), [Announcement.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/entity/Announcement.java), [InAppNotification.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/entity/InAppNotification.java), [NotificationAndAnnouncementService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/notification/service/NotificationAndAnnouncementService.java), audience targeting across `ALL`, `BRANCH`, `BATCH`, and `DRIVE`, companion email job scheduling, stale reminder suppression, lifecycle states `ACCEPTED -> DELIVERED -> READ -> ACKNOWLEDGED`, cross-student tampering protection throwing `AccessDeniedException` -> HTTP 403 Forbidden in [GlobalExceptionHandler.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/shared/exception/GlobalExceptionHandler.java), student [NotificationCenter.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/components/NotificationCenter/NotificationCenter.jsx) drawer, and TPO announcement management page [TpoAnnouncementsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoAnnouncementsPage.jsx) at `/tpo/announcements`).

---

## 3. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` (verified via audit without unnecessary test reruns to preserve file timestamps).
* **Result:** **145 tests run, 0 failures, 0 errors, 0 skipped**.
* **Breakdown:**
  * 103 pre-existing tests across Auth, Student Profile, Resumes, Academic Verification, Drives, and Applications pass cleanly.
  * 42 tests in Day 12 notification and background jobs coverage:
    * `JobQueueRepositoryTest` (7 tests: claim, attempt count, expiry reclaim, reaper).
    * `DurableJobRunnerTest` (5 tests: claim, backoff, reaper, unknown type, handler execution outside active DB transaction).
    * `HandlersTest` (5 tests: generic email, reminder suppression on cancelled status / passed deadline, placeholder cleanup).
    * `JobQueueServiceTest` (2 tests: after-commit enqueue vs rollback).
    * `TpoJobAdminControllerTest` (3 tests: TPO access, student 403, payload sanitization).
    * `StudentNotificationControllerTest` (5 tests: student unread count, student get notifications, TPO 403, unauthenticated 403, cross-student modification 403).
    * `TpoAnnouncementControllerTest` (5 tests: TPO create announcement, TPO list announcements, student 403, unauthenticated 403, validation error on blank title).
    * `NotificationAndAnnouncementServiceTest` (10 tests: branch audience, all audience with both `STUDENT` and `ROLE_STUDENT` role names, distinct read vs acknowledged states, cross-user isolation and notification immutability under tampering, batch audience, drive audience with active applicant included and non-applicant & withdrawn applicants excluded, companion email enqueue on commit vs omitted when disabled, automatic transition from ACCEPTED to DELIVERED on fetch, paginated TPO announcements).

### Frontend Quality & Production Build
* **Linting:** `npm run lint` from `frontend/` -> 0 errors, 9 non-blocking warnings (fast-refresh export separation and synchronous `setState` in `useEffect` consistent with all established project routes).
* **Build:** `npm run build` from `frontend/` -> Vite production build succeeded in 725ms (1,918 modules transformed).

### Runtime Services
* **Backend (`http://localhost:8081`):** Active (`actuator/health` status `UP`, MySQL 8.4 `UP`, Mailpit `localhost:1025` `UP`, readiness/liveness probes `UP`).
* **Frontend (`http://localhost:5173/`):** Active, serving all student routes and `/tpo/announcements` with HTTP 200.

### Manual Verification Evidence
* **TPO Announcement & Email Dispatch Flow:**
  1. TPO logged in and published an announcement targeting students with optional companion email enabled.
  2. The announcement was verified visible in the student account inbox via the Notification Center drawer.
  3. The companion email was verified received in local Mailpit at `http://localhost:8025/`.
  4. *Note on Mailpit:* Confirms internal job queue processing, transaction synchronization, and local SMTP dispatch; does not represent proof of external internet SMTP delivery (Mailpit is a local development sink).

### Known Limitations
* **Automated Browser QA Blocked:** Headless browser subagent execution could not run because Playwright driver binary download from Microsoft Azure CDN failed with HTTP 404 (`playwright-1.57.0-win32_x64.zip`). Browser validation is documented through manual end-to-end verification.

---

## 4. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly local-only and untouched (SHA-256 verified).
* Personal notes (`docs/day-11-complete-notes.md`) remains local-only and ignored.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.
* Day 12 detailed architecture and verification notes (`docs/day-12-complete-notes.md`) remains untracked and preserved.

---

## 5. Verification Commands

* **Backend Test Suite:** `cd backend && .\mvnw.cmd test`
* **Frontend Lint:** `cd frontend && npm run lint`
* **Frontend Production Build:** `cd frontend && npm run build`
* **Actuator Health:** `Invoke-RestMethod http://localhost:8081/actuator/health`
* **Git Status:** `git status`

---

## 6. Next Target According to Authoritative Handbook

* **Next Authorized Task:** **Day 13**
* **Retained Packages:**
  * **T25:** Core journey checkpoint and data consistency review (seed data script, end-to-end happy path verification, API collection update).
  * **T26:** Ordered rounds and prerequisites (round ordering, prerequisite qualification checks, TPO round management UI).
* **Handbook Reference:** Lines 798–876 of `docs/PlacementDesk-30-Day-Implementation-Handbook.md`
