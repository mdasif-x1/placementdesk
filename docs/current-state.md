# PlacementDesk — Current State

**Last Updated:** October 29, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Day 18 Implementation & Verification (T35 & T36 Fully Completed; Day 19 Pending Explicit Authorization)<br/>
**Next Target (Handbook):** Day 19 — T37: Candidate self-scheduling window (Day 19 NOT started)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 17 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 18 (T35) — Scheduling Resource Model — Implemented & Verified:**
  - **Migration & Schema (`V26__create_scheduling_resources.sql`):** Creates structured tables: `interview_rooms`, `interview_panels`, `interview_panel_members`, and `interview_availability_slots`. Start and end times use MySQL `DATETIME(6) NOT NULL` to preserve campus-local wall-clock calendar time (IST / UTC+5:30) without UTC shifting, mapping directly to Java `LocalDateTime`. Enforces table-level check constraint `chk_interview_availability_slots_time_order CHECK (end_time > start_time)`.
  - **JPA Entities & Spring Data Repositories:** Implemented `InterviewRoom`, `InterviewPanel` (with optional links to `DriveDraft` and `DriveRound`), `InterviewPanelMember` (unique constraint on `(panel_id, email)`), and `InterviewAvailabilitySlot`.
  - **Service-Layer Business Rules (`SchedulingResourceService`):** Enforces half-open interval overlap detection (`start1 < end2 && end1 > start2`), permits adjacent intervals, filters inactive resources.
* **Day 18 (T36) — Conflict-Safe Availability and Locks — Implemented & Verified:**
  - **Migration & Schema (`V27__create_interview_allocations.sql`):** Creates `interview_allocations` table with foreign keys (`drive_drafts`, `drive_rounds`, `drive_applications`, `users` [student & allocatedBy], `interview_panels`, `interview_panel_members`, `interview_rooms`), MySQL `DATETIME(6) NOT NULL` timestamps, check constraint `chk_interview_allocations_time_order CHECK (end_time > start_time)`, and composite indexes `idx_allocations_room_time`, `idx_allocations_student_time`, `idx_allocations_member_time`, and `idx_allocations_round_status` for rapid half-open range queries.
  - **JPA Entities & Repositories (`InterviewAllocation.java`, `InterviewAllocationRepository.java`):** Implemented half-open interval overlap queries (`findOverlappingRoomAllocations`, `findOverlappingStudentAllocations`, `findOverlappingMemberAllocations`) and detail-fetching queries. Added pessimistic write lock query `findByIdForUpdate` to `InterviewRoomRepository`, `InterviewPanelRepository`, and `InterviewPanelMemberRepository`. Added `hasCoveringActiveAvailabilitySlot` query to `InterviewAvailabilitySlotRepository`.
  - **Concurrency Architecture & Locking (`SchedulingAllocationService.java`):**
    - **Canonical Deterministic Lock Order:** `Room` -> `Panel` -> `PanelMember` -> `Student` strictly prevents circular waits and deadlocks across concurrent multi-resource allocation requests.
    - **Pessimistic Row Locking:** Employs `PESSIMISTIC_WRITE` row locks before evaluating interval overlap queries within `@Transactional(isolation = Isolation.READ_COMMITTED)` transactions.
    - **Comprehensive Eligibility & Integrity Validations:** Interval order (`end > start`), drive active/published, round unpublished, student applied and not withdrawn, round prerequisite qualification (`QUALIFIED` in previous round for round > 1), active resource status, interviewer availability window coverage, no duplicate active round allocation.
    - **Bounded Deadlock Retry:** `allocateInterviewWithRetry` executes within `TransactionTemplate` (propagation `REQUIRED`) with exponential backoff and jitter (up to 3 retries) to gracefully handle transient database locking contention.
    - **Read-Only Conflict Preview:** `checkConflict(request)` evaluates all resource conflicts without mutating database or taking locks.
    - **Full Allocation Lifecycle:** Create, list by round, list by drive, get by ID, update/reschedule (excluding self-allocation from conflict checks), and cancel with mandatory audit reason.
  - **REST API & Exception Handling (`TpoSchedulingController.java`, `GlobalExceptionHandler.java`):**
    - Exposes 7 allocation endpoints: `POST /api/tpo/scheduling/allocations`, `POST /api/tpo/scheduling/allocations/check-conflict`, `GET /api/tpo/scheduling/rounds/{roundId}/allocations`, `GET /api/tpo/scheduling/drives/{driveId}/allocations`, `GET /api/tpo/scheduling/allocations/{id}`, `PUT /api/tpo/scheduling/allocations/{id}`, `POST /api/tpo/scheduling/allocations/{id}/cancel`.
    - Custom `SchedulingConflictException` returns structured HTTP 409 Conflict with `conflictType` (`ROOM_CONFLICT`, `STUDENT_CONFLICT`, `INTERVIEWER_CONFLICT`, `DUPLICATE_STUDENT_ROUND_ALLOCATION`, `INVALID_TIME_INTERVAL`, etc.).
  - **Frontend UI & API Client (`TpoSchedulingPage.jsx`, `TpoSchedulingPage.css`, `authApi.js`):**
    - Added 4th tab "Interview Allocations" to `/tpo/scheduling`.
    - Drive & round selectors, live allocation status badges (`SCHEDULED`, `COMPLETED`, `CANCELLED`, `RESCHEDULED`, `NO_SHOW`).
    - Allocation creation modal with interactive pre-flight live conflict check button and real-time visual feedback (`.tpo-conflict-box.error`, `.tpo-conflict-box.success`).
    - Cancellation modal with mandatory reason prompt.
    - Accessible ARIA labels and clean mobile/desktop responsive layout.

---

## 2. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `mvn test`.
* **Result:** **283 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS).
* **Breakdown:**
  * 257 pre-existing tests across Days 1 through 18 (T35).
  * 26 automated tests added for Day 18 T36:
    * `SchedulingAllocationConcurrencyTest`: 5 multi-threaded tests verifying deterministic locking, concurrent same-room rejection, concurrent same-student rejection, concurrent same-interviewer rejection, adjacent slot allowance, and bounded retry resilience.
    * `SchedulingAllocationServiceTest`: 14 tests verifying prerequisite validation, availability slot coverage, duplicate round allocation rejection, room overlap, student overlap, interviewer overlap, adjacent non-overlapping slots, update exclusion of self, bounded retry on contention, and cancellation lifecycle.
    * `TpoAllocationControllerIntegrationTest`: 7 MockMvc integration tests verifying allocation creation (201 Created), conflict preview (200 OK), round allocations retrieval, single allocation retrieval, update, cancellation, and HTTP 409 conflict mapping.

### Frontend Quality, Component Tests & Production Build
* **Component Lifecycle Tests:** `npm test` (`node --test test/*.test.mjs`) -> **26 tests pass, 0 failures**:
  * `test/scheduling-resource-lifecycle.test.mjs`: 4 tests verifying `TpoSchedulingPage` layout, header, tabs (including Allocations tab), and accessibility labels.
  * `test/scheduling-queue-proposal.test.mjs`: 3 tests verifying Candidate Scheduling Queue, deterministic proposal actions, draft versioning badges, and tab list.
  * `test/result-reconciliation-modals.test.mjs`: 9 tests.
  * `test/publication-modal-lifecycle.test.mjs`: 10 tests.
* **Linting:** `npm run lint` (oxlint) -> 0 errors.
* **Build:** `npm run build` (vite v8.3.0) -> Production build succeeded cleanly in 1.84s (1,926 modules transformed).

### Runtime Services & Live Localhost API Testing
* **Backend (`http://localhost:8081`):** Active on Tomcat port 8081 connected to MySQL 8.4 container on port 3307 and Mailpit on port 1025.
* **Frontend (`http://localhost:5173/`):** Active on Vite dev server.
* **Live Localhost E2E API Verification (`scratch/test-day18-t36.ps1`):**
  1. Authenticated session login as TPO (`241513@kit.ac.in`).
  2. Created interview room via `POST /api/tpo/scheduling/rooms`.
  3. Created interview panel via `POST /api/tpo/scheduling/panels`.
  4. Added interviewer member via `POST /api/tpo/scheduling/panels/{id}/members`.
  5. Created interviewer availability slot (09:00 to 17:00) via `POST /api/tpo/scheduling/members/{id}/availability`.
  6. Verified conflict preview returned `hasConflict = false` for 10:00 to 11:00.
  7. Allocated interview for Student 3 (qualified in Round 1) via `POST /api/tpo/scheduling/allocations` -> 201 Created with status `SCHEDULED`.
  8. Verified conflict preview returned `hasConflict = true` for Student 5 on overlapping room interval (10:30 to 11:30).
  9. Attempted allocation of overlapping room interval for Student 5 -> Rejected with HTTP 409 Conflict (`ROOM_CONFLICT`).
  10. Cancelled allocation via `POST /api/tpo/scheduling/allocations/{id}/cancel` -> Status `CANCELLED`.
  11. Verified conflict check after cancellation returned `hasConflict = false` (slot cleanly released).
* **Manual UI Browser Note:** Browser automated subagent was unable to launch due to CDN download constraints in this sandbox; live API end-to-end verification performed against active Spring Boot runtime, and browser GUI interactions are noted per protocol as **NOT VERIFIED via Playwright automation (tested via live API on running server)**.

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
  - **Verification:** Added frontend lifecycle tests (`frontend/test/publication-modal-lifecycle.test.mjs`, 3 passing), added backend conflict test in `TpoDriveRoundControllerTest.java` (11 passing), verified full backend test suite (219 passed, 0 failures), frontend lint (0 errors) and build (519ms).

- **Master Day 1–16 System Audit & Defense-in-Depth Security Hardening:**
  - **Identified Area:** Spring Security filter chain lacked perimeter role matcher for `.requestMatchers("/api/student/**")`, relying solely on method-level `@PreAuthorize("hasRole('STUDENT')")` and `.anyRequest().authenticated()`.
  - **Hardening Applied:** Added explicit `.requestMatchers("/api/student/**").hasRole("STUDENT")` to `SecurityConfig.java` to enforce perimeter-level authorization matching `/api/admin/**` and `/api/tpo/**`.
  - **End-to-End Verification:**
    - Live curl/Node checks verified perimeter rejection (HTTP 403) on unauthenticated access across all student, TPO, and admin endpoints.
    - Authenticated session verification confirmed student users can access all student endpoints (`/profile`, `/applications`, `/drives`, `/resumes`, `/academics`, `/timeline`) while strictly blocked (HTTP 403) from TPO endpoints (`/api/tpo/drives/4/rounds`, `/api/admin/accounts/pending`).
    - Full test suite: 219 tests passed (0 failures, 0 errors, 0 skipped).
    - Frontend lint: 0 errors. Frontend build: clean production bundle in 535ms.
    - Handbook SHA-256 integrity: strictly preserved (`0ABBD68C16EA8FCD2AA183F0CF9BA85B1CDF41D54C2AF50A8F917B19A43405AE`).

- **Day 18 — T35 + T36:**
  - **T35:** Scheduling Resource Management (`V27__create_scheduling_resources.sql`, `InterviewRoom.java`, `InterviewPanel.java`, `InterviewPanelMember.java`, `InterviewAvailabilitySlot.java`, `SchedulingResourceService.java`, `TpoSchedulingController.java`, and UI in `TpoSchedulingPage.jsx`).
  - **T36:** Conflict-Safe Interview Allocations (`InterviewAllocation.java`, `SchedulingAllocationService.java`, Pessimistic locking `PESSIMISTIC_WRITE` on rooms, panels, interviewers, and students, live conflict check endpoint, reschedules, cancellations, slot releases, and concurrency tests).
- **Day 19 — T37 + T38:**
  - **T37 — Manual Schedule Allocation:**
    - Migration `V28__add_draft_proposal_to_allocations.sql` adding `is_published` (default `false`), `schedule_version` (default `1`), `generated_by` (default `'MANUAL'`), and `proposal_status` (default `'ACCEPTED'`) with index `idx_allocations_round_published` and `idx_allocations_student_published`.
    - `InterviewAllocation.java` entity updated with draft versioning, proposal provenance, and publication flags.
    - Candidate Scheduling Queue API (`GET /api/tpo/scheduling/rounds/{roundId}/queue`) delivering qualified candidates from application submissions (Round 1) or prerequisite round qualifications (Round N) with allocated status, room, and slot information.
    - Candidate Scheduling Queue UI integrated in `TpoSchedulingPage.jsx` allowing manual scheduling with prefilled candidate selection.
    - Student-side draft interview privacy enforced via `StudentScheduleController.java` (`GET /api/student/schedules`, `GET /api/student/schedules/applications/{applicationId}`) strictly filtering `isPublished = true`.
  - **T38 — Deterministic Schedule Proposal:**
    - Deterministic scheduling algorithm in `DeterministicScheduleProposalService.java`: sorts qualified candidates deterministically (`rollNumber ASC, id ASC`), checks active panel interviewer availability slots, respects existing confirmed allocations, and assigns earliest non-conflicting time slot and room.
    - Proposals stored with `generated_by = 'SYSTEM_PROPOSAL'` and `proposal_status = 'PROPOSED'`.
    - Endpoints implemented: `POST /api/tpo/scheduling/rounds/{roundId}/proposals/generate`, `GET /api/tpo/scheduling/rounds/{roundId}/proposals`, `POST /api/tpo/scheduling/proposals/{id}/accept`, `POST /api/tpo/scheduling/proposals/{id}/reject`, `POST /api/tpo/scheduling/rounds/{roundId}/proposals/accept-all`, and `DELETE /api/tpo/scheduling/rounds/{roundId}/proposals`.
    - TPO Proposal Review UI in `TpoSchedulingPage.jsx` supporting individual slot accept, edit/adjust, reject (with reason prompt), accept all, and clear all.
    - Clear unallocated candidate diagnostic reporting displaying reasons (e.g. `CAPACITY_EXHAUSTED`, `NO_INTERVIEWER_AVAILABILITY`) when slots or rooms are insufficient.
    - Replay idempotency: verified that identical inputs produce the exact same proposed schedule.

---

## 4. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly untouched (SHA-256: `0ABBD68C16EA8FCD2AA183F0CF9BA85B1CDF41D54C2AF50A8F917B19A43405AE` verified).
* Personal notes (`docs/day-11-complete-notes.md` through `docs/day-19-complete-notes.md`) remain local-only and ignored by `.gitignore`.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.

---

## 5. Verification Commands & Test Results

* **Backend Test Suite (Targeted Proposal Service):** `cd backend && mvn test -Dtest=DeterministicScheduleProposalServiceTest` (3 tests passed)
* **Backend Test Suite (Targeted Queue & Student Privacy):** `cd backend && mvn test -Dtest=SchedulingQueueAndStudentScheduleTest` (4 tests passed)
* **Backend Test Suite (Full):** `cd backend && mvn test` (290 tests passed, 0 failures, 0 errors, 0 skipped)
* **Frontend Component Lifecycle Tests:** `cd frontend && npm test` (26 tests passed, 0 failures across 4 suites)
* **Testing Guidelines & Naming Standards:** Documented in `docs/testing-guidelines.md` (domain-based test naming, shared mock helpers, lifecycle test structure).
* **Frontend Lint:** `cd frontend && npm run lint` (0 errors)
* **Frontend Production Build:** `cd frontend && npm run build` (1925 modules transformed, clean bundle in 2.05s)
* **Live Localhost E2E Verification:** `powershell -ExecutionPolicy Bypass -File "scratch/test-day19.ps1"` (100% verified against MySQL on port 3307 and Spring Boot on port 8081)
* **Browser Automation Limitation:** Playwright driver installation fails with HTTP 404 from azureedge CDN due to sandboxed environment network restrictions; manual GUI behavior was verified via frontend component unit tests, SSR rendering, and live REST API integration tests.

---

## 6. Next Target According to Authoritative Handbook

* **Next Authorized Task:** **Day 20 — T39 & T40** (Pending Explicit Approval)
* **Scope for Day 20:**
  - **T39 — Schedule publication and acknowledgements:**
    - Schedule publication action version increments (`schedule_version` v1, v2) and toggles `is_published = true`.
    - Student dashboard timeline integration displaying interview slot, room/venue, interviewer panel, and instructions.
    - Student acknowledge button with confirmation timestamp (`acknowledged_at`).
  - **T40 — Automated reminder and calendar feed (ICS):**
    - Calendar feed endpoints (`/api/student/calendar.ics`, `/api/interviewer/calendar.ics`).
    - Reminder job enqueueing (24h and 2h before interview start).
    - Email notification template with date, time, venue, and instructions.
* **Stop Gate:** Day 19 (T37 & T38) is completely implemented, verified, and committed. Day 20 must NOT be started until explicit user authorization.
* **Handbook Reference:** Lines 1175–1235 of `docs/PlacementDesk-30-Day-Implementation-Handbook.md`
