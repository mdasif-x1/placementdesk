# PlacementDesk — Current State

**Last Updated:** October 30, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Day 28 Implementation & Verification (T55 & T56 Fully Completed; Day 29 Pending Explicit Authorization)<br/>
**Next Target (Handbook):** Day 29 — Backup/Restore Rehearsal & Safe Post-Deployment Changes (T57 + T58)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 27 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 28 (T55) — Concurrency and Failure Recovery Tests — Implemented & Verified:**
  - **Duplicate Apply Prevention:** Implemented `DriveApplicationConcurrencyTest.java` (2 tests: multi-threaded concurrent application submission proving exactly one record persists with loser receiving clean HTTP 409 Conflict, never HTTP 500).
  - **Round Publication Concurrency:** Implemented `RoundPublicationConcurrencyTest.java` (2 tests: multi-threaded concurrent round publication proving optimistic locking prevents duplicate publication with loser receiving clean HTTP 409 Conflict, never HTTP 500).
  - **Job Queue Recovery & Isolation:** Implemented `JobQueueRecoveryIntegrationTest.java` (4 tests: worker lease polling, exponential backoff on transient failure, terminal DLQ transition on max retries, and transactional isolation proving failed background jobs do not roll back committed user actions).
  - **Schedule Allocation Concurrency:** Hardened `SchedulingAllocationConcurrencyTest.java` (5 tests passing: conflict prevention on overlapping interview allocations for panels and candidates).
  - **Crash-Window Reasoning Documentation:** Authored `docs/concurrency-and-recovery.md` detailing database transactions, locking/versioning, and failure recovery across Apply, Publish, Schedule, and Offer workflows.
* **Day 28 (T56) — Hosted Release Candidate — Implemented & Verified:**
  - **Production Configuration:** Created `backend/src/main/resources/application-prod.yml` externalizing all sensitive configuration (datasource, mail, ports, CORS origins, cookie SameSite/Secure) via environment variables with zero secrets committed.
  - **Security & Session Cookies:** Updated `SecurityConfig.java` to inject `CookieSerializer` bean for `SESSION` cookies (`SameSite=None`, `Secure=true`) and configure `CookieCsrfTokenRepository` with matching SameSite/Secure attributes and parameterized CORS origins.
  - **Frontend SPA Routing:** Created `frontend/vercel.json` with rewrite rules `[{"source": "/(.*)", "destination": "/"}]` to support seamless client-side routing on Vercel CDN.
  - **Backend Containerization:** Created multi-stage `backend/Dockerfile` with `maven:3.9.9-eclipse-temurin-21` build stage and secure `eclipse-temurin:21-jre-jammy` runtime stage with dynamic port binding for Render. Added `backend/.dockerignore`.
  - **Frontend Absolute URL & Credentials:** Updated `frontend/src/main.jsx` global fetch interceptor to support absolute `VITE_API_BASE_URL` targets, auto-attach `credentials: 'include'` for cross-origin hosted cookies, attach `X-XSRF-TOKEN` on mutating requests, and avoid token leakage to external third-party domains.
  - **Deployment Guide:** Authored `docs/deployment-guide.md` containing architectural diagram, sanitized environment variables reference, Render backend setup, Vercel frontend setup, cross-origin cookie security, cold-start handling with `safeFetchRead`, and operational verification runbook.

---

## 2. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `mvn -f backend/pom.xml test`.
* **Result:** **420 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS).
* **Breakdown:**
  * 412 pre-existing tests across Days 1 through 27.
  * 8 new tests for Day 28 (T55):
    - `DriveApplicationConcurrencyTest` (2 tests)
    - `RoundPublicationConcurrencyTest` (2 tests)
    - `JobQueueRecoveryIntegrationTest` (4 tests)

### Frontend Quality, Component Tests & Production Build
* **Component Lifecycle & A11y Tests:** `npm --prefix frontend test` (`node --test test/*.test.mjs`) -> **70 tests pass, 0 failures across 16 suites**:
  * `test/accessibility-quality-gate.test.mjs`: 8 tests verifying forms, dialog semantics, keyboard trapping, and contrast tokens.
  * `test/actionable-dashboards.test.mjs`: 5 tests.
  * `test/offer-withdrawal.test.mjs`: 3 tests.
  * `test/drive-completion-reconciliation.test.mjs`: 3 tests.
  * `test/offer-issuance.test.mjs`: 4 tests.
  * `test/offer-response-workflow.test.mjs`: 3 tests.
  * `test/scheduling-live-updates.test.mjs`: 3 tests.
  * `test/failed-work-queue.test.mjs`: 4 tests.
  * `test/student-schedule-views.test.mjs`: 3 tests.
  * `test/placement-day-board.test.mjs`: 3 tests.
  * `test/schedule-publication-acknowledgement.test.mjs`: 2 tests.
  * `test/schedule-rescheduling-history.test.mjs`: 3 tests.
  * `test/scheduling-resource-lifecycle.test.mjs`: 4 tests.
  * `test/scheduling-queue-proposal.test.mjs`: 3 tests.
  * `test/result-reconciliation-modals.test.mjs`: 9 tests.
  * `test/publication-modal-lifecycle.test.mjs`: 10 tests.
* **Browser Acceptance Tests (Playwright E2E):** `npm --prefix frontend run test:e2e` -> **4 tests pass, 0 failures**:
  * `[Desktop Chrome] › e2e/student-onboarding-journey.spec.js`: PASSED
  * `[Desktop Chrome] › e2e/drive-placement-journey.spec.js`: PASSED
  * `[Tablet Chrome] › e2e/student-onboarding-journey.spec.js`: PASSED
  * `[Tablet Chrome] › e2e/drive-placement-journey.spec.js`: PASSED
* **Linting:** `npm --prefix frontend run lint` (oxlint) -> 0 errors, 36 baseline warnings (0 new warnings).
* **Production Build:** `npm --prefix frontend run build` (vite v8.3.0) -> Production build succeeded cleanly in 1.31s (1,939 modules transformed).

---

## 3. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly untouched (SHA-256: `0ABBD68C16EA8FCD2AA183F0CF9BA85B1CDF41D54C2AF50A8F917B19A43405AE` verified).
* Personal completion notes (`docs/day-11-complete-notes.md` through `docs/day-27-complete-notes.md`) remain local-only and ignored by `.gitignore`.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.
* Six tracked files with pre-existing line-ending differences preserved unstaged:
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/controller/StudentDashboardController.java`
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/controller/TpoDashboardController.java`
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/dto/StudentDashboardSummaryResponse.java`
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/dto/TpoDashboardSummaryResponse.java`
  - `frontend/src/api/authApi.js`
  - `frontend/src/routes/TpoDashboardPage.css`

---

## 4. Verification Commands

* **Backend Test Suite:** `mvn -f backend/pom.xml test` (420 tests passed, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS)
* **Frontend Unit & Component Tests:** `npm --prefix frontend test` (70 tests passed, 0 failures across 16 suites)
* **Frontend E2E Acceptance Suite:** `npm --prefix frontend run test:e2e` (4 passed across Desktop and Tablet Chrome viewports)
* **Frontend Linter:** `npm --prefix frontend run lint` (0 errors)
* **Frontend Production Build:** `npm --prefix frontend run build` (Clean build in 1.31s)
* **Database Migration & Health:** `docker exec placementdesk-mysql mysql -uplacementdesk -pplacementdesk_local placementdesk -e "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 3;"` (Version 34 successful)
