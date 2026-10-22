# PlacementDesk — Current State

**Last Updated:** October 22, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Day 17 Implementation & Verification (T33 & T34)<br/>
**Next Target (Handbook):** Day 18 — Scheduling resources aur conflict-safe bookings (T35 & T36)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 16 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 17 (T33 & T34) — Implemented & Verified:**
  - **T33 (Result Corrections & Version History):** Auditable result correction path supported by migration `V25__add_result_correction_history.sql`, extending `drive_round_results` with `@Version Integer version` and `is_corrected` flag, and adding immutable `drive_round_result_corrections` audit ledger. TPO correction endpoint (`POST /api/tpo/drives/{driveId}/rounds/{roundId}/results/{resultId}/correct`) enforces mandatory justification reasons (min 5 chars), optimistic concurrency control, and physical result retention (zero SQL `DELETE`). Recalculates application downstream statuses (`REJECTED`, `SHORTLISTED`, `SELECTED`) with audit entries. Updates student application timeline (`GET /api/student/applications/{id}/timeline`) exposing `isCorrected: true` and polite review summaries without leaking internal TPO remarks. Companion email notifications are enqueued post-commit strictly for the affected candidate.
  - **T34 (Result Reliability, Invalidation Rules & Reconciliation):** Non-destructive invalidation policy. Rejecting an earlier round outcome detects downstream dependencies without silent destructive deletion, creating review items in `drive_review_work_items` with status `REQUIRES_REVIEW` and issue type `DOWNSTREAM_DISCREPANCY`. TPO Review Work Queue UI modal in `TpoDriveRoundsPage.jsx` provides pending badges, discrepancy inspection, manual resolution workflow (`POST .../review-queue/{itemId}/resolve`), and on-demand reconciliation scan trigger. Idempotent `ResultReconciliationService` and scheduled runner `ResultReconciliationScheduler` (`${placementdesk.reconciliation.cron:0 0 */4 * * *}`, running every 4 hours by default) detect impossible state combinations across drives without creating duplicate work items.

---

## 2. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `./mvnw test`.
* **Result:** **237 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS).
* **Breakdown:**
  * 219 pre-existing tests across Auth, Student Profile, Resumes, Academic Verification, Drives, Applications, Notifications, Day 13/14 Rounds/Publication, Day 15 Timeline/Staging, and Day 16 CSV Review/Publication.
  * 18 automated tests added for Day 17 (T33 + T34):
    * `DriveRoundServiceTest`: 18 tests total (including result correction validation, version increments, immutable correction history persistence, mandatory reason rejection, downstream discrepancy detection, and application status recalculation).
    * `ResultReconciliationServiceTest`: 3 tests (idempotent discrepancy detection, consistent drive bypass, multi-drive reconciliation scans).
    * `TpoDriveRoundControllerTest`: 15 tests (result correction 200 OK, validation errors 400 Bad Request, correction history 200 OK, student 403 Forbidden enforcement).
    * `TpoReviewQueueControllerTest`: 4 tests (review work queue retrieval, resolution actions, reconciliation scan triggers, and role-based access control).

### Frontend Quality, Component Tests & Production Build
* **Component Lifecycle Tests:** `node --test test/day17ModalsLifecycle.test.mjs test/publicationModalLifecycle.test.mjs` -> **19 tests pass, 0 failures** in 274ms.
* **Linting:** `npm run lint` (oxlint) -> 0 errors, 12 non-blocking compiler warnings.
* **Build:** `npm run build` (vite v8.3.0) -> Production build succeeded in 662ms (1,923 modules transformed, `dist/index.html` 0.45 kB, `dist/assets/index-*.css` 110.77 kB, `dist/assets/index-*.js` 474.62 kB).

### Runtime Services
* **Backend (`http://localhost:8081`):** Active (`actuator/health` status `UP`, MySQL 8.4 `UP`, Mailpit `localhost:1025` `UP`, readiness/liveness probes `UP`).
* **Frontend (`http://localhost:5173/`):** Active, serving TPO rounds page with enhanced CSV review modal, error filter, error CSV download, safe publication controls, and verified TPO drive/round status management.

---

## 3. Day-by-Day Milestone Summary (Days 1–16)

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
- **Day 16 — T31 + T32:**
  - **T31:** CSV error review and expiry (`V24__update_csv_staging_lifecycle.sql` updating batch check constraint to `UPLOADED`, `VALIDATED_WITH_ERRORS`, `READY`, `EXPIRED`, `PUBLISHED` and adding `version` column, `exportErrorRowsCsv` generating sanitized error-report CSV, `CsvStagingBatchExpiryScheduler` hourly cleanup, re-upload batch immutability, `TpoDriveRoundsPage.jsx` "Only show errors" filter and error report download).
  - **T32:** Safe CSV import publication (`POST .../batches/{batchId}/publish`, `PublishStagedResultsRequest.java`, optimistic locking on batch and round version, pre-publication live DB revalidation, atomic transaction writing round results and application status cascades, idempotency guards, missing students non-rejection rule, and post-commit companion email enqueueing).
- **Post-Day 16 Defect Resolution (Ordered Drive Rounds 500 Error):**
  - **Identified Failure:** `GET /api/tpo/drives/{driveId}/rounds` and `POST /api/tpo/drives/{driveId}/rounds` threw `java.sql.SQLSyntaxErrorException: Unknown column 'created_by' in 'field list'` in MySQL.
  - **Root Cause:** `DriveRound.java`, `DriveRoundResult.java`, and `CsvResultStagingBatch.java` extended `BaseEntity.java` which assumed `created_by` and `updated_by` columns. The Flyway migrations (`V21__create_drive_rounds.sql`, `V22__add_version_to_drive_rounds.sql`, `V23__create_csv_result_staging.sql`, `V24__update_csv_staging_lifecycle.sql`) only contain `created_at` and `updated_at` (audit actor tracking is handled via relational keys: `drive_round_audit_logs.performed_by`, `drive_round_results.entered_by_user_id`, `csv_result_staging_batches.uploaded_by_user_id`).
  - **Fix Applied:** Decoupled `DriveRound`, `DriveRoundResult`, and `CsvResultStagingBatch` from `BaseEntity`, retaining `@EntityListeners(AuditingEntityListener.class)` with `@CreatedDate createdAt` and `@LastModifiedDate updatedAt`.
  - **Verification:** Unit and integration tests (218 tests, 0 failures), frontend lint and build clean, live curl tests against running MySQL 8.4 backend on port 8081 verified HTTP 200 OK on empty rounds and HTTP 201 CREATED with persistence in `drive_rounds` and `drive_round_audit_logs`.
- **Post-Day 16 Defect Resolution (Round Publication Preview Modal Lifecycle):**
  - **Identified Bug:** On `/tpo/drives/{driveId}/rounds`, clicking "Confirm & Automatically Publish" in the Round Publication Preview modal successfully published round results on the backend, but the modal was not safely protected against rapid duplicate submissions, button text was mismatched ("Confirm & Atomically Publish"), errors were not surfaced inside the modal upon failure, and round/participant state synchronization needed immediate modal closure on confirmed success.
  - **Root Cause & Fix Applied:**
    1. Added `if (!selectedRound || submitting) return;` guard to prevent duplicate in-flight publication requests.
    2. Updated button text and status to `{submitting ? 'Publishing...' : 'Confirm & Automatically Publish'}`.
    3. Disabled Cancel, Close (`✕`), and backdrop dismiss actions during active submission.
    4. Automatically closed modal (`setShowPreviewModal(false); setPreviewData(null);`) immediately upon confirmed backend publication response, followed by state refreshes via `setSelectedRound`, `loadRounds()`, and `loadParticipants()`.
    5. Added error banner inside the modal body on publication rejection so the user can see actual failure causes and retry.
    6. Synchronized `selectedRound` in `loadRounds` to prevent stale UI state.
  - **Verification:** Added frontend lifecycle tests (`frontend/test/publicationModalLifecycle.test.mjs`, 3 passing), added backend conflict test in `TpoDriveRoundControllerTest.java` (11 passing), verified full backend test suite (219 passed, 0 failures), frontend lint (0 errors) and build (519ms).

- **Master Day 1–16 System Audit & Defense-in-Depth Security Hardening:**
  - **Identified Area:** Spring Security filter chain lacked perimeter role matcher for `.requestMatchers("/api/student/**")`, relying solely on method-level `@PreAuthorize("hasRole('STUDENT')")` and `.anyRequest().authenticated()`.
  - **Hardening Applied:** Added explicit `.requestMatchers("/api/student/**").hasRole("STUDENT")` to `SecurityConfig.java` to enforce perimeter-level authorization matching `/api/admin/**` and `/api/tpo/**`.
  - **End-to-End Verification:**
    - Live curl/Node checks verified perimeter rejection (HTTP 403) on unauthenticated access across all student, TPO, and admin endpoints.
    - Authenticated session verification confirmed student users can access all student endpoints (`/profile`, `/applications`, `/drives`, `/resumes`, `/academics`, `/timeline`) while strictly blocked (HTTP 403) from TPO endpoints (`/api/tpo/drives/4/rounds`, `/api/admin/accounts/pending`).
    - Full test suite: 219 tests passed (0 failures, 0 errors, 0 skipped).
    - Frontend lint: 0 errors. Frontend build: clean production bundle in 535ms.
    - Handbook SHA-256 integrity: strictly preserved (`0ABBD68C16EA8FCD2AA183F0CF9BA85B1CDF41D54C2AF50A8F917B19A43405AE`).

---

## 4. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly untouched (SHA-256 verified).
* Personal notes (`docs/day-11-complete-notes.md`, `docs/day-12-complete-notes.md`, `docs/day-13-complete-notes.md`, `docs/day-14-complete-notes.md`, `docs/day-15-complete-notes.md`, `docs/day-16-complete-notes.md`, `docs/day-17-complete-notes.md`) remain local-only and ignored by `.gitignore`.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.

---

## 5. Verification Commands

* **Backend Test Suite (Targeted):** `cd backend && mvn test "-Dtest=DriveRoundServiceTest,ResultReconciliationServiceTest,TpoDriveRoundControllerTest,TpoReviewQueueControllerTest"`
* **Backend Test Suite (Full):** `cd backend && mvn test`
* **Frontend Component Lifecycle Tests:** `cd frontend && node --test test/day17ModalsLifecycle.test.mjs test/publicationModalLifecycle.test.mjs`
* **Frontend Lint:** `cd frontend && npm run lint`
* **Frontend Production Build:** `cd frontend && npm run build`
* **Git Status:** `git status`
* **Git Check:** `git diff --check`

---

## 6. Next Target According to Authoritative Handbook

* **Next Authorized Task:** **Day 18**
* **Retained Packages:**
  * **T35:** Scheduling resource model (Interview panels, members, rooms, and availability structured data; JPA, Flyway, admin UI).
  * **T36:** Conflict-safe availability and locks (Prevent double-booking interviewer/room/student; MySQL locks, transactions, unique constraints).
* **Handbook Reference:** Lines 1068–1120 of `docs/PlacementDesk-30-Day-Implementation-Handbook.md`
