# PlacementDesk — Rolling Implementation Audit & Remediation Log

**Project:** PlacementDesk (Single-College Modular Monolith)<br/>
**Authoritative Reference:** `docs/PlacementDesk-30-Day-Implementation-Handbook.md`<br/>
**Current Git Branch:** `feature/profile-polish-and-drive-drafts`<br/>
**Base Commit:** `b5ef771` (with Day 10 changes staged)<br/>
**Audit Purpose:** Durable, rolling technical verification record documenting audit findings, defect root-cause analyses, code fixes, automated test outputs, and remaining gaps as implementation advances across project milestones.<br/>

---

## 1. Audit Methodology & Quality Gates

Every implementation phase undergoes a five-point verification gate before work is declared `VERIFIED`:
1. **Contract Audit:** Endpoints, DTO validations, security role boundaries (`STUDENT` vs `TPO`), and entity state machines verified against the handbook.
2. **Schema & Migration Audit:** Flyway migrations checked for non-destructive evolution, foreign key constraints, unique indexes, and BaseEntity auditing columns.
3. **Automated Test Gate:** Unit and integration tests executed via Maven (`.\mvnw.cmd test`), requiring 0 failures and 0 errors.
4. **Frontend Build & Linter Gate:** Production bundle compilation (`npm run build`) and static analysis (`npm run lint` via Oxlint), with 0 errors and cataloged baseline warnings.
5. **Freeze & Scope Boundary Enforcement:** Future-day tasks (e.g., Day 11+) remain strictly read-only and uncommitted until authorized.

---

## 2. Audit History & Milestone Entries

### Entry 1: Days 1–9 Comprehensive Audit & Reconciliation (October 16, 2026)
* **Audited Milestones:** Tasks T01 through T18 (Days 1–9).
* **Summary of Findings:**
  * Days 1–8 foundations (`identity`, `studentProfile`, `academicVerification`, `studentResume`, `companyDrive` drafts, V1–V14) were substantially complete in `04c5fd6`.
  * Day 9 lifecycle state machine (V15) was operational.
  * **Two genuine defects discovered:** Multi-branch eligibility tokenization failure in T18, and non-hermetic test property validation in T14.
* **Remediation Outcome:** Both defects patched with minimal targeted edits, protected by regression unit tests, and verified.
* **Historical Reference:** Supersedes the initial Day 1–9 reconciliation report (`docs/day-1-to-9-audit-reconciliation.md`).

### Entry 2: Day 10 Pre-Implementation Boundary Inspection (October 16, 2026)
* **Inspected Milestones:** Tasks T19 (Student Drive Discovery) & T20 (Atomic Drive Application).
* **Summary of Findings:**
  * Six working-tree files existed containing uncommitted T19 code.
  * Found that `V16__create_drive_applications.sql` and `DriveApplicationService.java` were partially committed in `04c5fd6`, but omitted `resume_version_id` snapshotting and idempotency keys, and had 0 unit tests.
* **Remediation Outcome:** Day 10 implementation was temporarily frozen until Days 1–9 were reconciled and frozen in commit `b5ef771`.

### Entry 3: Day 10 Implementation & Verification Audit (October 17, 2026)
* **Audited Milestones:** Tasks T19 (Student Drive Discovery) & T20 (Atomic Drive Application).
* **Summary of Findings:**
  * **T19 Discovery:** Backend listing service (`StudentDriveListingService.java`) and repository query (`DriveDraftRepository.findStudentVisibleDrives`) provide robust filtering (branch, batch, status, search) and pagination. Frontend (`StudentDrivesPage.jsx`) integrates responsive cards, skeleton loaders, and URL search query parameter retention. Verified with 4 unit tests in `StudentDriveListingServiceTest.java`.
  * **T20 Applications:** Resolved the schema gap by introducing Flyway migration `V17__add_resume_version_to_drive_applications.sql`, adding `resume_version_id` referencing `student_resume_versions(id)`. Injected `StudentResumeService` into `DriveApplicationService.java` to atomically snapshot the active resume version inside `@Transactional apply()`. Enforced submission-time eligibility/deadline rechecks, duplicate rejection via database constraint `uq_drive_application_student`, double-click protection (`isApplying`), and application receipt card rendering. Verified with 7 unit tests in `DriveApplicationServiceTest.java`.
* **Remediation Outcome:** Day 10 tasks T19 and T20 are fully implemented, verified with 11 new tests (70 total), and staged for commit.
* **Detailed Reference:** See `docs/day-10-complete-notes.md`.

---

## 3. Defect & Remediation Registry

### DEF-01: Multi-Branch Eligibility Matching Regex Failure
* **Milestone / Task:** Day 9 / Task T18 (Explainable Eligibility Engine)
* **Severity:** High (Functional Defect — eligible students rejected from drives)
* **File:** `backend/src/main/java/com/placementdesk/placementdesk_backend/companyDrive/service/DriveEligibilityService.java`
* **Root Cause Analysis:**
  In `DriveDraftService` and `DriveCriteriaSnapshot`, allowed branches are persisted as newline-separated strings (`\n` or `\r\n`). In `DriveEligibilityService.checkBranchEligibility()`, allowed branches were parsed using `.split(",")`. As a result, drives specifying multiple branches (such as `CSE\nECE`) parsed into a single token `"cse\nece"`. When matched against student branch `"cse"`, `.contains("cse")` returned `false`, incorrectly returning reason code `BRANCH_NOT_ALLOWED`.
* **Remediation Applied:**
  Updated the regex in `DriveEligibilityService.java` to `.split("[,\\r\\n]+")` with trim and lowercase normalization:
  ```java
  List<String> branches = Arrays.stream(
          allowedBranches.replace("[", "").replace("]", "").replace("\"", "").split("[,\\r\\n]+")
      )
      .map(String::trim)
      .filter(value -> !value.isEmpty())
      .map(value -> value.toLowerCase(Locale.ROOT))
      .toList();
  ```
* **Test Verification:**
  Added regression unit tests `matchingNewlineSeparatedBranchShouldBeEligible()` and `differentBranchWithNewlineSeparatedSnapshotShouldBeRejected()` in `DriveEligibilityServiceTest.java`. All 9 tests passed.

### DEF-02: Non-Hermetic Test Environment Property Validation
* **Milestone / Task:** Day 7 / Task T14 (Private Resume Storage)
* **Severity:** Medium (Build/CI Resilience Defect)
* **File:** `backend/src/main/resources/application-test.yml`
* **Root Cause Analysis:**
  `SupabaseStorageProperties.java` validates `@NotBlank` for `url`, `serviceRoleKey`, and `bucket`. On clean machines or CI runners without local host OS environment variables set, Spring context startup failed with `MethodArgumentNotValidException`.
* **Remediation Applied:**
  Added safe mock defaults under `placementdesk.storage.supabase` in `application-test.yml` (active under `test` profile only). Production configuration and validation remain strictly intact.
* **Test Verification:**
  `PlacementdeskBackendApplicationTests` boots cleanly with `BUILD SUCCESS`.

---

## 4. Current Verification Gates & Evidence

* **Backend Test Suite:**
  * Command: `cd backend && .\mvnw.cmd test`
  * Execution Date: October 17, 2026
  * Result: **`BUILD SUCCESS`** (19.658s total time).
  * Metrics: **70 tests run, 0 failures, 0 errors, 0 skipped**.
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
    * `DriveApplicationServiceTest`: 7 passed (Added Day 10)
    * `StudentDriveListingServiceTest`: 4 passed (Added Day 10)
    * `PlacementdeskBackendApplicationTests`: 1 passed
* **Frontend Static Analysis:**
  * Command: `cd frontend && npm run lint`
  * Execution Date: October 17, 2026
  * Result: **0 errors, 8 pre-existing warnings** (Oxlint v1.81.0 on 22 files). 2 fast-refresh component exports, 6 effect `setState` calls.
* **Frontend Production Build:**
  * Command: `cd frontend && npm run build`
  * Execution Date: October 17, 2026
  * Result: **`vite build` SUCCESS** in 609ms (1,910 modules transformed).

---

## 5. Outstanding Gaps & Pre-Implementation Blockers

The following gaps are cataloged for resolution when future milestones are authorized:

1. **Task T03 (Testcontainers Execution):**
   * Automated tests currently execute against H2 (`MODE=MySQL`). Full Testcontainers Docker integration testing is documented in the handbook but deferred to CI.
2. **Tasks T19 & T20 Gaps Resolved:**
   * Both T19 listing integration/unit tests and T20 V17 schema migration, resume snapshotting, and `DriveApplicationServiceTest` have been successfully implemented and verified.
3. **Task T21 (Application Tracking and Withdrawal):**
   * Next handbook milestone scheduled for Day 11.

---

## 6. Historical Archive References

* [`docs/day-5-complete-audit-report.md`](day-5-complete-audit-report.md) — Comprehensive historical milestone audit from Day 5 (October 6, 2026), documenting the baseline before T09 frontend and T10 password reset completion.
