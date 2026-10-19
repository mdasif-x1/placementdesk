# PlacementDesk — Current State

**Last Updated:** October 19, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Day 14 Closure + Day 15 Implementation (T29 & T30)<br/>
**Next Target (Handbook):** Day 16 — CSV review aur safe import publication (T31 & T32)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 14 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 14 (T27 & T28) — Fully Closed & Committed:**
  - **T27 (Manual Result Review and Atomic Publication):** Pre-publication distribution preview endpoint (`GET /api/tpo/drives/{driveId}/rounds/{roundId}/preview`) returning exact candidate distributions (`totalParticipants`, `evaluatedCount`, `unevaluatedCount`, `shortlistedCount`, `rejectedCount`, `onHoldCount`, `attendedCount`, `absentCount`) and validation warnings. React UI enhanced with applicant search by name/roll/email/branch, qualification status filtering, multi-row bulk selection with master toggle and bulk status updates, and a rich "Publication Preview Modal" confirming evaluation totals and impact before committing.
  - **T28 (Atomic Publication and Notification Trigger):** Optimistic locking (`@Version` on `DriveRound`, Flyway `V22__add_version_to_drive_rounds.sql`) preventing dirty writes and concurrent publication races; atomic transaction locks results against modification; and companion email notifications scheduled strictly within Spring `TransactionSynchronization.afterCommit()` via `JobQueueService.enqueueAfterCommit("EMAIL", ...)` avoiding external I/O within open DB transactions.
* **Day 15 (T29 & T30) — Implemented & Verified:**
  - **T29 (Student Result Timeline):** Student application detail and timeline endpoint (`GET /api/student/applications/{id}/timeline`) returning `DriveApplicationTimelineResponse` containing core application details, drive identity, and an ordered list of `StudentRoundTimelineItem`. Enforces strict student ownership (HTTP 403 Forbidden on foreign application access). Guarantees that draft/unpublished results are sanitized to `"Result pending"` with scores masked to `null`, internal TPO notes/remarks are completely excluded, and rejected applicants are blocked from seeing schedules or outcomes of subsequent rounds. Frontend integrates a mobile-first, responsive visual timeline within `StudentApplicationsPage.jsx` with badges for `"Result pending"`, `"Qualified for next round"`, and `"Not selected"`.
  - **T30 (CSV Result Staging):** TPO-authorized CSV upload endpoint (`POST /api/tpo/drives/{driveId}/rounds/{roundId}/csv-staging/upload`), sample template generator (`GET /api/tpo/drives/{driveId}/rounds/{roundId}/csv-staging/template`), batch detail endpoint (`GET /api/tpo/drives/{driveId}/rounds/{roundId}/csv-staging/batches/{batchId}`), and batch listing endpoint. Staging schema (`V23__create_csv_result_staging.sql`) creates `csv_result_staging_batches` and `csv_result_staging_rows`. Parsing is executed using Apache Commons CSV with comprehensive row validation: missing headers, unknown applications, duplicate rows within batch, unassigned participants for round, roll number mismatches, invalid status codes, and empty values. Formula-injection sanitization (`CsvFormulaSanitizer`) protects against spreadsheet execution payloads (`=`, `+`, `-`, `@`). Crucially, uploading a CSV only creates staging records and performs zero direct mutation on live application results. Frontend in `TpoDriveRoundsPage.jsx` provides a dedicated CSV Staging Sandbox with live batch statistics and row-by-row error auditing.

---

## 2. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `cd backend && .\mvnw.cmd test`.
* **Result:** **187 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS in 34.140s).
* **Breakdown:**
  * 168 pre-existing tests across Auth, Student Profile, Resumes, Academic Verification, Drives, Applications, Notifications, and Day 13/14 Rounds/Publication.
  * 8 tests for T29:
    * `StudentResultTimelineServiceTest` (5 tests: happy path timeline, draft result masking to "Result pending", internal TPO remarks exclusion, rejected candidate subsequent round schedule truncation, foreign student application access denial).
    * `StudentApplicationControllerTest` (3 tests: timeline retrieval HTTP 200, foreign application HTTP 403, unauthenticated HTTP 401).
  * 11 tests for T30:
    * `CsvResultStagingServiceTest` (7 tests: valid CSV parsing and staging persistence, row validation reporting for multiple errors, duplicate row detection within uploaded batch, rejection of candidate not assigned to target round, formula injection neutralizing, missing required headers rejection, template column parity with parser expectations).
    * `TpoCsvResultControllerTest` (4 tests: CSV upload HTTP 201 Created, template download HTTP 200 with attachment header, student role rejection HTTP 403 Forbidden, batch review retrieval HTTP 200).

### Frontend Quality & Production Build
* **Linting:** `cd frontend && npm run lint` -> 0 errors, 10 non-blocking warnings (consistent with project baseline).
* **Build:** `cd frontend && npm run build` -> Vite production build succeeded in 573ms (1,920 modules transformed, `dist/index.html` 0.45 kB, `dist/assets/index-*.css` 110.89 kB, `dist/assets/index-*.js` 447.88 kB).

### Runtime Services
* **Backend (`http://localhost:8081`):** Active (`actuator/health` status `UP`, MySQL 8.4 `UP`, Mailpit `localhost:1025` `UP`, readiness/liveness probes `UP`).
* **Frontend (`http://localhost:5173/`):** Active, serving all student routes (`/applications` with responsive timeline drawer) and TPO routes (`/tpo/drives/:driveId/rounds` with CSV staging sandbox modal).

---

## 3. Day-by-Day Milestone Summary (Days 1–15)

- **Day 1 — T01 + T02:** Project scope freeze, modular monolith architecture contract (`docs/adr/0001-architecture.md`), non-goals (no CTC blocking, no microservices/Kafka/Redis), workspace bootstrap (Java 21, Spring Boot, React 19 + Vite, EditorConfig).
- **Day 2 — T03 + T04:** Database foundation (`docker-compose.yml`, MySQL 8.4 on port 3307, Mailpit, Flyway V1–V3 migrations, JPA BaseEntity auditing, `docs/db-conventions.md`), responsive UI shell (`src/components/AppShell`, tokens, responsive layout across mobile/tablet/desktop).
- **Day 3 — T05 + T06:** CI validation workflow (`.github/workflows/ci.yml`), Actuator health/readiness probes, springdoc OpenAPI (`/swagger-ui/index.html`), Docker Compose local dev stack.
- **Day 4 — T07 + T08:** Student registration with validation (`RegisterRequest.java`, BCrypt password hashing, pending approval default), Spring Session JDBC (`V4__add_spring_session_tables.sql`), session login/logout (`/api/auth/login`, `/api/auth/logout`, `/api/auth/me`), React router route protection (`ProtectedRoute.jsx`).
- **Day 5 — T09 + T10:** Out-of-band profile-controlled TPO bootstrap (`TpoBootstrapRunner.java`), TPO account administration queue, student approval/deactivation/reactivation with mandatory audited reasons (`V5__add_account_audit_logs.sql`), active session revocation on deactivation (`SessionRevocationService.java`), secure SHA-256 password reset (`V6__add_password_reset_tokens.sql`, `V7__add_email_jobs.sql`, `ResetPasswordPage.jsx`).
- **Day 6 — T11 + T12:** Student profile onboarding (`V8__extend_student_profiles_for_onboarding.sql`, draft save & final submit, server-computed completeness checklist, `StudentProfilePage.jsx`), academic record verification (`V9__create_academic_verification_tables.sql`, student academic submission `StudentAcademicPage.jsx`, TPO verification queue `TpoAcademicVerificationPage.jsx`, immutable verified academic snapshots).
- **Day 7 — T13 + T14:** Academic correction requests (`V10__create_academic_correction_requests.sql`, student request form `StudentAcademicCorrectionPage.jsx`, TPO review `TpoAcademicCorrectionPage.jsx`, atomic snapshot version increment on approval, existing verified data unchanged while pending), private versioned resume storage (`V11__create_student_resume_tables.sql`, Supabase storage integration with signed URLs, active resume selection, `StudentResumesPage.jsx`).
- **Day 8 — T15 + T16:** Profile experience sections (`V12__add_student_profile_experience_sections.sql`, projects, internships, certifications, skill tags), student dashboard completeness score (`Dashboard.jsx`), TPO 360-degree student detail view (`TpoStudentAdminPage.jsx`), company administration (`V13__create_companies.sql`, `TpoCompanyAdminPage.jsx`), drive draft creation & management (`V14__create_drive_drafts.sql`, `TpoDriveDraftsPage.jsx`, criteria & deadline validation).
- **Day 9 — T17 + T18:** Audited drive lifecycle (`V15__add_drive_lifecycle_and_criteria_snapshots.sql`, state machine: DRAFT, PUBLISHED, CLOSED, IN_PROGRESS, COMPLETED, CANCELLED, criteria snapshot freezing on publish, mandatory audit reasons for close/cancel, audited deadline extensions), explainable eligibility engine (`DriveEligibilityService.java`, preview endpoint `/api/student/drives/{id}/eligibility`, reason codes, fix links in frontend).
- **Day 10 — T19 + T20:** Student drive discovery (`StudentDriveListingService.java`, `DriveEligibilityController.java`, `StudentDrivesPage.jsx`, responsive filter/search/pagination controls, URL query param retention, skeleton loader), atomic drive applications (`V16__create_drive_applications.sql`, `V17__add_resume_version_to_drive_applications.sql`, `DriveApplicationService.java`, atomic `@Transactional` boundary, submission-time eligibility/deadline recheck, duplicate submission rejection via DB unique constraint `uq_drive_application_student`, point-in-time snapshotting of criteria version, academic version, and active resume version, double-click protection, and structured application receipt card).
- **Day 11 — T21 + T22:** Application tracking and audited withdrawal (`V18__enhance_drive_applications_and_add_audit_logs.sql`, `StudentApplicationsPage.jsx`, timeline drawer, withdrawal modal) and applicant management with safe CSV export (`TpoApplicantsPage.jsx`, formula injection sanitization).
- **Day 12 — T23 + T24:**
  - **T23:** Durable background jobs queue (`V19__create_job_queue_table.sql`, `JobQueue.java`, `JobQueueRepository.java`, `DurableJobRunner.java`, atomic leased worker claims, capped backoff, lease reaper, non-transactional external I/O execution, `JobQueueService.java` after-commit synchronization, handlers for `EMAIL`, `REMINDER`, and `CLEANUP`, `FailedJobsController.java` `/api/tpo/jobs/failed`).
  - **T24:** In-app notifications and targeted announcements (`V20__create_notifications_and_announcements.sql`, `Announcement.java`, `InAppNotification.java`, `NotificationAndAnnouncementService.java`, audience targeting across `ALL`, `BRANCH`, `BATCH`, and `DRIVE`, companion email job scheduling, stale reminder suppression, lifecycle states `ACCEPTED -> DELIVERED -> READ -> ACKNOWLEDGED`, cross-student tampering protection throwing `AccessDeniedException` -> HTTP 403 Forbidden in `GlobalExceptionHandler.java`, student `NotificationCenter.jsx` drawer, and TPO announcement management page `TpoAnnouncementsPage.jsx` at `/tpo/announcements`).
- **Day 13 — T25 + T26:**
  - **T25:** Core student application journey checkpoint (`CoreJourneyCheckpointIntegrationTest.java`), idempotent seed script (`seed-core-journey.sql`), and API contracts documentation update (`docs/api-contracts.md`).
  - **T26:** Ordered drive rounds and prerequisite rules (`V21__create_drive_rounds.sql`, `DriveRound.java`, `DriveRoundResult.java`, `DriveRoundAuditLog.java`, `DriveRoundService.java`, duplicate sequence rejection, Round N qualification prerequisite from Round N - 1, out-of-order publication protection, unsafe round mutation/deletion locks once results recorded or published, `TpoDriveRoundController.java`, and TPO Ordered Rounds UI `TpoDriveRoundsPage.jsx` at `/tpo/drives/:driveId/rounds`).
- **Day 14 — T27 + T28:**
  - **T27:** Manual result entry and distribution preview (`GET /api/tpo/drives/{driveId}/rounds/{roundId}/preview`, `DriveRoundService.java`, `TpoDriveRoundController.java`, React table with filters, search, multi-row bulk selection, and publication confirmation modal).
  - **T28:** Atomic publication and after-commit notification scheduling (`V22__add_version_to_drive_rounds.sql` optimistic locking, `@Transactional` atomic batch lock and qualification cascades, `JobQueueService.enqueueAfterCommit("EMAIL", ...)` companion notifications, and `DriveRoundAtomicPublicationIntegrationTest.java`).
- **Day 15 — T29 + T30:**
  - **T29:** Student result timeline (`GET /api/student/applications/{id}/timeline`, `DriveApplicationTimelineResponse.java`, `StudentRoundTimelineItem.java`, masking draft results, hiding internal TPO remarks, truncating post-rejection rounds, React timeline drawer in `StudentApplicationsPage.jsx`).
  - **T30:** CSV result staging (`V23__create_csv_result_staging.sql`, `CsvResultStagingBatch.java`, `CsvResultStagingRow.java`, `CsvResultStagingService.java`, `TpoCsvResultController.java`, Apache Commons CSV parser with formula injection sanitization, row-by-row error reporting, template generator, zero mutation on live results, React staging review sandbox in `TpoDriveRoundsPage.jsx`).

---

## 4. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly untouched (SHA-256 verified).
* Personal notes (`docs/day-11-complete-notes.md`, `docs/day-12-complete-notes.md`, `docs/day-13-complete-notes.md`, `docs/day-14-complete-notes.md`, `docs/day-15-complete-notes.md`) remain local-only and ignored by `.gitignore`.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.

---

## 5. Verification Commands

* **Backend Test Suite:** `cd backend && .\mvnw.cmd test`
* **Frontend Lint:** `cd frontend && npm run lint`
* **Frontend Production Build:** `cd frontend && npm run build`
* **Actuator Health:** `Invoke-RestMethod http://localhost:8081/actuator/health`
* **Git Status:** `git status`

---

## 6. Next Target According to Authoritative Handbook

* **Next Authorized Task:** **Day 16**
* **Retained Packages:**
  * **T31:** CSV error review and expiry (Staging batch statuses: UPLOADED, VALIDATED_WITH_ERRORS, READY, EXPIRED, PUBLISHED; review UI row-level errors with filter "only errors"; expiry job for old unpublished batches; reupload creates new batch while old batch remains immutable; download error report CSV).
  * **T32:** Safe CSV import publication (Validated CSV batch publish with stale and duplicate protection, transactions, version checks, idempotent publish).
* **Handbook Reference:** Lines 960–1005 of `docs/PlacementDesk-30-Day-Implementation-Handbook.md`
