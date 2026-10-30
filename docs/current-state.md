# PlacementDesk — Current State

**Last Updated:** October 30, 2026<br/>
**Auditor/Maintainer:** Antigravity AI Pair Programmer<br/>
**Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Current Authorized Scope:** Day 29 Implementation & Verification (T57 Completed & Committed in `78f2545`; T58 Implemented & Verified; Awaiting User Approval to Commit)<br/>
**Next Target (Handbook):** Day 30 — Clean-Clone Rehearsal & Verified Final Release (T59 + T60) (Not started)<br/>

---

## 1. Executive Summary & Implementation Status

PlacementDesk is a single-college placement management modular monolith built with Java 21, Spring Boot 4.1.1, MySQL 8.4 with Flyway migrations, and React 19 with Vite.

* **Day 1 through Day 28 Scope:** Fully implemented, verified, tested, and aligned with authoritative handbook requirements.
* **Day 29 (T57) — Backup and Restore Rehearsal — Implemented & Committed (`78f2545`):**
  - **Automated MySQL Backup:** Implemented `scripts/backup-db.ps1` taking consistent non-blocking dumps (`--single-transaction --quick --routines --triggers --hex-blob --no-tablespaces --default-character-set=utf8mb4`), computing SHA-256 integrity checksums, generating table row-count manifests across 18 core tables, and exporting resume storage metadata. Credentials passed securely via Docker container environment `MYSQL_PWD` without CLI exposure.
  - **Isolated Safe Restore:** Implemented `scripts/restore-db.ps1` featuring strict database identifier validation (`^[a-zA-Z0-9_]+$`), system schema blocking (`mysql`, `sys`, `information_schema`, `performance_schema`), permanent rejection of active production databases (`placementdesk`, `placementdesk_prod`, etc.), checksum verification, automatic isolated failed-target cleanup, and post-restore row count parity verification across all 18 core tables.
  - **Post-Restore Suppression:** Implemented atomic transaction `scripts/post-restore-suppression.sql` safely releasing orphaned worker leases (`locked_until = NULL, status = 'FAILED'`), suppressing stale historical background jobs, and expiring unconsumed password reset tokens (`used_at = CURRENT_TIMESTAMP(6)`).
  - **Storage Reconciliation:** Implemented `scripts/reconcile-storage.ps1` evaluating candidate resume metadata against storage bucket path rules and reporting explicit operational status (`LOCAL_METADATA_VALIDATED_REMOTE_STORAGE_NOT_QUERIED`, `FORMAT_DISCREPANCIES_DETECTED`, `FULLY_RECONCILED`).
  - **Rehearsal Runbook:** Authored `docs/backup-and-restore-rehearsal.md` documenting non-blocking dump parameters, RPO (< 1 hour), RTO (< 15 minutes; rehearsed locally at < 15 seconds), and pre-release/post-restore checklists.
* **Day 29 (T58) — Safe Post-Deployment Change Process — Implemented & Verified:**
  - **Safe Change & Rollback Playbook:** Authored `docs/safe-change-and-rollback-playbook.md` detailing:
    - End-to-end 6-phase change lifecycle (`issue -> branch -> migration -> tests -> deploy -> verify`).
    - Additive Flyway migration patterns, safeguards against destructive DDL, Expand-Migrate-Contract pattern, MySQL 8.4 instant DDL considerations, and production failed migration resolution runbook.
    - 12-factor runtime configuration, secrets prevention in Git/logs/bundles, frontend `VITE_*` public variables vs backend secrets, and secret rotation runbook.
    - Dual-tier rollback strategy: Vercel frontend instant rollback/promotion (~2s), Render backend container rollback (<3 min), justification for why database schema must NOT be blindly rolled back, and forward-fix vs rollback decision matrix.
    - Post-deployment smoke verification runbook (actuator probes, release info check, CSRF bootstrap, session flow).
  - **Operational Release Metadata Demo Change:**
    - Implemented `ReleaseInfoContributor.java` exposing structured operational release metadata (`app.name`, `app.version`, `app.status`) via Spring Boot Actuator `/actuator/info` without leaking environment variables or secrets.
    - Added automated verification test in `SecurityAuthorizationMatrixTest.java` (`anonymousActuatorInfo_AllowedWithReleaseMetadata`).
    - 100% backward-compatible, zero-downtime, zero database schema alteration required.

---

## 2. Test Suite & Runtime Verification Status

### Backend Test Suite
* **Evidence Source:** Surefire reports in `backend/target/surefire-reports` executed via `mvn -f backend/pom.xml test`.
* **Result:** **421 tests run, 0 failures, 0 errors, 0 skipped** (BUILD SUCCESS).
* **Breakdown:**
  * 420 pre-existing tests across Days 1 through 28.
  * 1 new test for Day 29 (T58):
    - `SecurityAuthorizationMatrixTest.anonymousActuatorInfo_AllowedWithReleaseMetadata` (Verifies `/actuator/info` returns HTTP 200 with structured release metadata and zero credential leakage).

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
  * `[Desktop Chrome] › e2e/student-onboarding-journey.spec.js`: PASSED (4.4s)
  * `[Desktop Chrome] › e2e/drive-placement-journey.spec.js`: PASSED (2.8s)
  * `[Tablet Chrome] › e2e/student-onboarding-journey.spec.js`: PASSED (4.4s)
  * `[Tablet Chrome] › e2e/drive-placement-journey.spec.js`: PASSED (2.8s)
* **Linting:** `npm --prefix frontend run lint` (oxlint) -> 0 errors, 36 baseline warnings (0 new warnings).
* **Production Build:** `npm --prefix frontend run build` (vite v8.3.0) -> Production build succeeded cleanly in 889ms (1,939 modules transformed).

---

## 3. Protected Files & Working Tree State

* Authoritative handbook (`docs/PlacementDesk-30-Day-Implementation-Handbook.md`) remains strictly untouched (SHA-256: `0ABBD68C16EA8FCD2AA183F0CF9BA85B1CDF41D54C2AF50A8F917B19A43405AE` verified).
* Personal completion notes (`docs/day-11-complete-notes.md` through `docs/day-27-complete-notes.md`) remain local-only and ignored by `.gitignore`.
* Historical reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`) remains untracked and preserved.
* Ten tracked files with pre-existing working-tree changes preserved unstaged:
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/controller/StudentDashboardController.java`
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/controller/TpoDashboardController.java`
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/dto/StudentDashboardSummaryResponse.java`
  - `backend/src/main/java/com/placementdesk/placementdesk_backend/dashboard/dto/TpoDashboardSummaryResponse.java`
  - `backend/src/main/resources/db/migration/V34__add_performance_indexes.sql`
  - `docs/performance.md`
  - `docs/security-review.md`
  - `frontend/src/api/authApi.js`
  - `frontend/src/routes/TpoDashboardPage.css`
  - `scripts/k6-load-smoke.js`

---

## 4. Verification Commands

* **Backend Test Suite:** `cmd /c "cd backend && mvnw.cmd test"` (421 tests passed, 0 failures, 0 errors, 0 skipped — BUILD SUCCESS)
* **Targeted Demo Change Test:** `cmd /c "cd backend && mvnw.cmd test -Dtest=SecurityAuthorizationMatrixTest"` (31 tests passed, 0 failures)
* **Frontend Unit & Component Tests:** `npm --prefix frontend test` (70 tests passed, 0 failures across 16 suites)
* **Frontend E2E Acceptance Suite:** `npm --prefix frontend run test:e2e` (4 passed across Desktop and Tablet Chrome viewports)
* **Frontend Linter:** `npm --prefix frontend run lint` (0 errors)
* **Frontend Production Build:** `npm --prefix frontend run build` (Clean build in 889ms)
* **Database Migration & Health:** `docker exec placementdesk-mysql mysql -uplacementdesk -pplacementdesk_local placementdesk -e "SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 3;"` (Version 34 successful)
