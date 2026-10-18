# PlacementDesk — Current State

**Last Updated:** October 18, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Day 13 Closure + Day 14 Implementation (T27 & T28)<br/>
**Next Target (Handbook):** Day 15 — T29 (Final Drive Selections & Offer Management) + T30 (Offer Letter Upload & Student Decision)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 14 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 13 (T25 & T26) — Fully Closed:**
  - **T25 (Core Journey Checkpoint & Data Consistency Review):** Cross-module data consistency review, idempotent seed script (`scripts/seed-core-journey.sql`) for clean DB bootstrap across TPO, students, company, drive, applications, rounds, and results with verified zero duplicates; end-to-end integration test (`CoreJourneyCheckpointIntegrationTest.java`) verifying complete happy path; API contracts updated in `docs/api-contracts.md`.
  - **T26 (Ordered Rounds and Prerequisites):** Drive rounds relational schema (`V21__create_drive_rounds.sql`), `DriveRound`, `DriveRoundResult`, `DriveRoundAuditLog` entities and repositories; duplicate sequence rejection (HTTP 400); dynamic participant derivation (Round 1 = all submitted, non-withdrawn applicants; Round N = strictly qualified from Round N - 1); out-of-order publication protection (Round N cannot be published if Round N - 1 unpublished, HTTP 409); unsafe round mutation/deletion locks once results are recorded or published; dedicated audit logging; and TPO Ordered Rounds management UI (`TpoDriveRoundsPage.jsx` and `.css`) at `/tpo/drives/:driveId/rounds` with responsive mobile/tablet/desktop layout.
* **Day 14 (T27 & T28) — Implemented & Verified:**
  - **T27 (Manual Result Review and Atomic Publication):** Pre-publication distribution preview endpoint (`GET /api/tpo/drives/{driveId}/rounds/{roundId}/preview`) returning exact candidate distributions (`totalParticipants`, `evaluatedCount`, `unevaluatedCount`, `shortlistedCount`, `rejectedCount`, `onHoldCount`, `attendedCount`, `absentCount`) and validation warnings. React UI enhanced with applicant search by name/roll/email/branch, qualification status filtering, multi-row bulk selection with master toggle and bulk status updates, and a rich "Publication Preview Modal" confirming evaluation totals and impact before committing.
  - **T28 (Atomic Publication and Notification Trigger):** Optimistic locking (`@Version` on `DriveRound`, Flyway `V22__add_version_to_drive_rounds.sql`) preventing dirty writes and concurrent publication races; atomic transaction locks results against modification; and companion email notifications scheduled strictly within Spring `TransactionSynchronization.afterCommit()` via `JobQueueService.enqueueAfterCommit("EMAIL", ...)` avoiding external I/O within open DB transactions.

---

## 2. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `cd backend && .\mvnw.cmd test`.
* **Result:** **168 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS in 29.156s).
* **Breakdown:**
  * 145 pre-existing tests across Auth, Student Profile, Resumes, Academic Verification, Drives, Applications, and Notifications pass cleanly.
  * 23 tests in Day 13 and Day 14 coverage:
    * `DriveRoundServiceTest` (11 tests: create round, duplicate sequence rejection, Round 1 applicant derivation, Round 2 qualification prerequisite derivation, out-of-order publication blocking, sequence update lock on published results, delete lock on recorded/published results, draft result recording, publication preview distribution & warnings, after-commit notification enqueuing, and optimistic locking conflict propagation).
    * `TpoDriveRoundControllerTest` (7 tests: list rounds for TPO, student 403 Forbidden, create round 201, list participants 200, record results 200, publish results 200, get publication preview 200).
    * `DriveRoundAtomicPublicationIntegrationTest` (4 tests: real JPA optimistic locking collision, preview mathematical consistency, atomic publication & post-commit notifications, and rollback simulation without partial state).
    * `CoreJourneyCheckpointIntegrationTest` (1 test: full happy path).

### Frontend Quality & Production Build
* **Linting:** `npm run lint` from `frontend/` -> 0 errors, 10 non-blocking warnings (conforming to established project baseline).
* **Build:** `npm run build` from `frontend/` -> Vite production build succeeded in 1.27s (1,920 modules transformed, `dist/index.html` 0.45 kB, `dist/assets/index-BpfQNCuV.css` 107.71 kB, `dist/assets/index-KKo44Bct.js` 442.21 kB).

### Runtime Services
* **Backend (`http://localhost:8081`):** Active (`actuator/health` status `UP`, MySQL 8.4 `UP`, Mailpit `localhost:1025` `UP`, readiness/liveness probes `UP`).
* **Frontend (`http://localhost:5173/`):** Active, serving all student and TPO routes including `/tpo/drives/:driveId/rounds` with preview modal and bulk status tools.

---

## 3. Scope Boundary

* **Stopped strictly at Day 14 boundary.**
* **Tasks T29 and T30 (Day 15: Final Drive Selections & Offer Management) have NOT been started.**


---

## 2. Day-by-Day Milestone Summary (Days 1–13)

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
- **Day 13 — T25 + T26:**
  - **T25:** Core student application journey checkpoint ([CoreJourneyCheckpointIntegrationTest.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/test/java/com/placementdesk/placementdesk_backend/companyDrive/CoreJourneyCheckpointIntegrationTest.java)), idempotent seed script ([seed-core-journey.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/scripts/seed-core-journey.sql)), and API contracts documentation update ([docs/api-contracts.md](file:///c:/Users/MD%20ASIF/Projects/placementdesk/docs/api-contracts.md)).
  - **T26:** Ordered drive rounds and prerequisite rules ([V21__create_drive_rounds.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V21__create_drive_rounds.sql), [DriveRound.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/entity/DriveRound.java), [DriveRoundResult.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/entity/DriveRoundResult.java), [DriveRoundAuditLog.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/entity/DriveRoundAuditLog.java), [DriveRoundService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/DriveRoundService.java), duplicate sequence rejection, Round N qualification prerequisite from Round N - 1, out-of-order publication protection, unsafe round mutation/deletion locks once results recorded or published, [TpoDriveRoundController.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/controller/TpoDriveRoundController.java), and TPO Ordered Rounds UI [TpoDriveRoundsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoDriveRoundsPage.jsx) at `/tpo/drives/:driveId/rounds`).

---

## 3. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `cd backend && .\mvnw.cmd test`.
* **Result:** **160 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS in 30.938s).
* **Breakdown:**
  * 145 pre-existing tests across Auth, Student Profile, Resumes, Academic Verification, Drives, Applications, and Day 12 Notifications pass cleanly.
  * 15 tests in Day 13 coverage:
    * `DriveRoundServiceTest` (8 tests: create round, duplicate sequence rejection, Round 1 applicant derivation, Round 2 qualification prerequisite derivation, out-of-order publication blocking, sequence update lock on published results, delete lock on recorded/published results, draft result recording and audit logging).
    * `TpoDriveRoundControllerTest` (6 tests: list rounds for TPO, student 403 Forbidden, create round 201, list participants 200, record results 200, publish results 200).
    * `CoreJourneyCheckpointIntegrationTest` (1 test: full happy path from student registration $\to$ verification $\to$ application $\to$ Round 1 $\to$ qualification $\to$ Round 2 prerequisite derivation).

### Frontend Quality & Production Build
* **Linting:** `npm run lint` from `frontend/` -> 0 errors, 10 non-blocking warnings (conforming to established project baseline).
* **Build:** `npm run build` from `frontend/` -> Vite production build succeeded in 691ms (1,920 modules transformed, `dist/index.html` 0.45 kB, `dist/assets/index-*.css` 105.38 kB, `dist/assets/index-*.js` 435.90 kB).

### Runtime Services
* **Backend (`http://localhost:8081`):** Active (`actuator/health` status `UP`, MySQL 8.4 `UP`, Mailpit `localhost:1025` `UP`, readiness/liveness probes `UP`).
* **Frontend (`http://localhost:5173/`):** Active, serving all student and TPO routes including `/tpo/drives/:driveId/rounds` with HTTP 200.

### Known Limitations
* **Automated Browser QA Blocked:** Headless browser subagent execution could not run because Playwright driver binary download from Microsoft Azure CDN failed with HTTP 404 (`playwright-1.57.0-win32_x64.zip`). Browser validation is documented through unit, integration, and HTTP slice verification.

---

## 4. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly local-only and untouched (SHA-256 verified).
* Personal notes (`docs/day-11-complete-notes.md`) remains local-only and ignored.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.
* Day 12 detailed architecture and verification notes (`docs/day-12-complete-notes.md`) remains untracked and preserved.
* Day 13 complete implementation and verification notes (`docs/day-13-complete-notes.md`) created and preserved.

---

## 5. Verification Commands

* **Backend Test Suite:** `cd backend && .\mvnw.cmd test`
* **Frontend Lint:** `cd frontend && npm run lint`
* **Frontend Production Build:** `cd frontend && npm run build`
* **Actuator Health:** `Invoke-RestMethod http://localhost:8081/actuator/health`
* **Git Status:** `git status`

---

## 6. Next Target According to Authoritative Handbook

* **Next Authorized Task:** **Day 14**
* **Retained Packages:**
  * **T27:** Manual result entry and preview (transactional draft results, React review table, candidate status transitions `SHORTLISTED`, `REJECTED`, `ON_HOLD`, atomic batch publication).
  * **T28:** Atomic publication and notification trigger (results publication transaction, student timeline integration, in-app and companion email notification trigger).
* **Handbook Reference:** Lines 852–910 of `docs/PlacementDesk-30-Day-Implementation-Handbook.md`
