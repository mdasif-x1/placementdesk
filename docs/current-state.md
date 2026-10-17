# PlacementDesk — Current State

**Last Updated:** October 17, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Days 1 through 11 Audit, Implementation, and Verification<br/>
**Next Target (Handbook):** Day 12 — T23 (Application Shortlisting & Review Actions) + T24 (Application Status Notifications)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 11 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 11 (T21 & T22):**
  - **T21 (Application Tracking & Withdrawal):** Student application tracking, audit-backed chronological status timeline, irreversible withdrawal within allowed window (drive `PUBLISHED` or `IN_PROGRESS`, strictly before application deadline, application in `SUBMITTED` status, reason up to 500 chars), duplicate reapplication permanently blocked via DB unique constraint.
  - **T22 (Applicant Management & Safe CSV Export):** TPO applicant review dashboard with multi-criteria filtering (branch, status, search, and 7-option eligibility compliance filter without DB migration), deterministic sorting and pagination (`ORDER BY appliedAt DESC, id DESC`), batch prefetching avoiding N+1 queries, Apache Commons CSV 1.14.0 export with numeric `Student ID` at column index 4, spreadsheet formula injection protection (`=`, `+`, `-`, `@`, `\t`, `\r` neutralized with leading `'`), proper RFC 4180 quoting, and sensitive credential exclusion.
  - **Seven-Option Eligibility Filter Implementation:** Evaluates current applicant compliance across `ELIGIBLE`, `PROFILE_INCOMPLETE`, `ACADEMICS_UNVERIFIED`, `CGPA_LOW`, `BACKLOG_LIMIT`, `BRANCH_NOT_ALLOWED`, and `BATCH_NOT_ALLOWED`. To match `DriveEligibilityService.evaluate()` condition order, `CGPA_LOW` and `BACKLOG_LIMIT` apply strictly to VERIFIED academic records. Applicants with missing profiles or unverified/missing academic records are classified under `ACADEMICS_UNVERIFIED` (and `PROFILE_INCOMPLETE` where profile is defective). Multi-rule violations match independently.
  - **Pagination Drift Documentation:** Standard offset `Pageable` is retained provisionally with deterministic sorting. Under concurrent applicant submissions during page navigation, offset drift (duplicate display across pages or skipped records) remains a documented operational trade-off until keyset/cursor pagination is introduced.

---

## 2. Day-by-Day Milestone Summary (Days 1–11)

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
- **Day 11 — T21 + T22:**
  - **T21:** Application tracking and audited withdrawal ([V18__enhance_drive_applications_and_add_audit_logs.sql](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/resources/db/migration/V18__enhance_drive_applications_and_add_audit_logs.sql), [DriveApplication.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/entity/DriveApplication.java), [DriveApplicationAuditLog.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/entity/DriveApplicationAuditLog.java), [DriveApplicationService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/DriveApplicationService.java), [StudentApplicationController.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/controller/StudentApplicationController.java), [StudentApplicationsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentApplicationsPage.jsx), [StudentApplicationsPage.css](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/StudentApplicationsPage.css), timeline audit drawer, irreversible withdrawal confirmation modal, reason up to 500 chars).
  - **T22:** Applicant management and safe CSV export ([TpoApplicantController.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/controller/TpoApplicantController.java), [TpoApplicantManagementService.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/TpoApplicantManagementService.java), [CsvFormulaSanitizer.java](file:///c:/Users/MD%20ASIF/Projects/placementdesk/backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/CsvFormulaSanitizer.java), `org.apache.commons:commons-csv:1.14.0`, [TpoApplicantsPage.jsx](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoApplicantsPage.jsx), [TpoApplicantsPage.css](file:///c:/Users/MD%20ASIF/Projects/placementdesk/frontend/src/routes/TpoApplicantsPage.css), dense desktop table, mobile/tablet card mode, formula-injection neutralization for `=`, `+`, `-`, `@`, `\t`, `\r` prefixes).

---

## 3. Current Verification Evidence

### Backend Build and Automated Tests
* **Command:** `.\mvnw.cmd test` from `backend/`
* **Result:** `BUILD SUCCESS` (22.075s)
* **Summary:** 103 tests run, 0 failures, 0 errors, 0 skipped.
  * `AcademicVerificationServiceTest`: 5 passed
  * `AcademicCorrectionServiceTest`: 4 passed
  * `DriveEligibilityServiceTest`: 9 passed
  * `DriveLifecycleServiceTest`: 8 passed
  * `DriveDraftServiceTest`: 6 passed
  * `RegistrationServiceTest`: 4 passed
  * `PasswordResetServiceTest`: 6 passed
  * `TpoAccountAdminServiceTest`: 6 passed
  * `StudentProfileServiceTest`: 5 passed
  * `StudentResumeServiceTest`: 5 passed
  * `DriveApplicationServiceTest`: 16 passed (Extended Day 11 with withdrawal, deadline recheck, audit logs, timelines)
  * `StudentDriveListingServiceTest`: 4 passed
  * `CsvFormulaSanitizerTest`: 8 passed (Added Day 11: formula prefixes `=`, `+`, `-`, `@`, `\t`, `\r`, safe strings, null/empty)
  * `TpoApplicantManagementServiceTest`: 7 passed (Added Day 11: enriched responses, pagination, unsupported status, unsupported eligibility filter, Student ID at CSV index 4, formula neutralization, comma/quote escaping)
  * `DriveApplicationRepositoryTest`: 9 passed (Added Day 11: comprehensive real JPQL tests against in-memory H2 MySQL mode covering all 7 compliance filter options, NULL/missing profiles and records, and overlapping multi-rule violations)
  * `PlacementdeskBackendApplicationTests`: 1 passed (Spring Boot 4.1.1 context startup with H2 test profile)

### Frontend Production Build
* **Command:** `npm run build` from `frontend/`
* **Result:** `vite build` completed successfully in 995ms.
* **Summary:** 1,914 modules transformed into production assets in `dist/`. Zero build errors.

## 3. Test Suite & Verification Status

### Backend Test Suite
* **Command:** `mvn test` from `backend/`
* **Result:** **143 tests run, 0 failures, 0 errors, 0 skipped**.
* **Coverage:**
  * All 103 pre-existing tests across Auth, Student Profile, Resumes, Academic Verification, Drives, and Applications pass.
  * 40 tests in Day 12 covering:
    * `JobQueueRepositoryTest` (7 tests: claim, attempt count, expiry reclaim, reaper).
    * `DurableJobRunnerTest` (5 tests: claim, backoff, reaper, unknown type, handler execution outside active DB transaction).
    * `HandlersTest` (5 tests: generic email, reminder suppression on cancelled status / passed deadline, placeholder cleanup).
    * `JobQueueServiceTest` (2 tests: after-commit enqueue vs rollback).
    * `TpoJobAdminControllerTest` (3 tests: TPO access, student 403, payload sanitization).
    * `StudentNotificationControllerTest` (4 tests: student get unread count, student get notifications, TPO 403, unauthenticated 403).
    * `TpoAnnouncementControllerTest` (5 tests: TPO create announcement, TPO list announcements, student 403, unauthenticated 403, validation error on blank title).
    * `NotificationAndAnnouncementServiceTest` (9 tests: branch audience, all audience, distinct read vs acknowledged states, cross-user isolation, batch audience, drive audience with active applicant included and non-applicant & withdrawn applicants excluded, companion email enqueue on commit vs omitted when disabled, automatic transition from ACCEPTED to DELIVERED on fetch, paginated TPO announcements).

### Frontend Linting & Production Build
* **Linting:** `npm run lint` from `frontend/` -> 0 errors, 8 pre-existing warnings (0 new warnings).
* **Build:** `npm run build` from `frontend/` -> Vite production build succeeded (1916 modules transformed).

---

## 4. Day 12 Completed Packages

### T23: Durable Background Jobs
* Generic database-backed queue table `job_queue` (Flyway `V19__create_job_queue_table.sql`).
* Leased atomic claim with `locked_by` unique claim tokens and `locked_until` lease expiration.
* Attempt-budget invariant (`attempts < maxAttempts`), capped exponential backoff, and crashed-worker reaper.
* Handlers: `EMAIL` (generic SMTP), `REMINDER` (stale/cancelled drive suppression), and `CLEANUP` (placeholder).
* Transaction synchronization via `JobQueueService.enqueueAfterCommit()`.
* TPO Failed Jobs Dashboard API (`GET /api/tpo/jobs/failed`) omitting sensitive payloads.

### T24: Notifications and Announcements
* Schema for targeted broadcasts and user notifications (Flyway `V20__create_notifications_and_announcements.sql`).
* Audience targeting for `ALL`, `BRANCH`, `BATCH`, and `DRIVE`.
* Full notification lifecycle: `ACCEPTED -> DELIVERED -> READ -> ACKNOWLEDGED` with distinct read and acknowledge actions.
* Recipient isolation protecting student notifications from cross-user access.
* Companion email job dispatch without holding business transactions.
* Responsive React Notification Center in `AppShell` with unread count badge, read/ack buttons, and empty/loading states.

---

## 5. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly local-only and untouched.
* Personal notes (`docs/day-11-complete-notes.md`) remains local-only and ignored.
* Historical reconciliation report `docs/day-1-to-9-audit-reconciliation.md` remains untracked and preserved.

---

## 6. Verification Commands

* **Backend Test Suite:** `cd backend && mvn test`
* **Frontend Lint:** `cd frontend && npm run lint`
* **Frontend Production Build:** `cd frontend && npm run build`
* **Git Status:** `git status`

---

## 7. Next Target According to Authoritative Handbook

* **Next Authorized Task:** **Day 13**
* **Handbook Reference:** Day 13 section of `docs/PlacementDesk-30-Day-Implementation-Handbook.md`

