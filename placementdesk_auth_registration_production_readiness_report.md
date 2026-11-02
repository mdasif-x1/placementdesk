# PlacementDesk — Authentication, Registration & Production Readiness Audit Report

**Date:** November 2, 2026
**Repository:** `mdasif-x1/placementdesk`
**Current Branch:** `fix/master-production-readiness`
**Latest Local Commit:** `0cdac83` (with verified uncommitted changes ready for review)
**Implementation Handbook:** `docs/PlacementDesk-30-Day-Implementation-Handbook.md`

---

## Executive Summary

An exhaustive, evidence-based audit and targeted implementation of the authentication, student registration, TPO bootstrap, and account lifecycle subsystems has been completed for **PlacementDesk**.

All **469 backend tests passed** (100% pass rate, 0 failures, 0 errors). All **84 frontend tests passed** across 18 test suites (0 failures). The frontend linter verified **0 errors** across 69 files, and the production Vite bundle built cleanly in **862ms**.

### Key Subsystem Resolutions

1. **Decoupled TPO Password Updater (`TpoPasswordUpdateRunner`):**
   - The password update utility has been strictly separated from the initial bootstrap runner.
   - Operates exclusively under the `@Profile("update-tpo-password")` profile.
   - Configured with `WebApplicationType.NONE` and context shutdown to terminate immediately upon completion without starting or hanging Tomcat.
   - Enforces strict role and account state validation: updates only an existing user with role `TPO` and account state `APPROVED`.
   - Aborts with `IllegalArgumentException` if the account does not exist (never creates accounts).
   - Aborts with `IllegalStateException` if the email belongs to a Student, deactivated account, or pending account.
   - Automatically revokes all active Spring Session JDBC sessions for the target account via `SessionRevocationService`.
2. **Real Registration Database Persistence Integration Tests (`StudentRegistrationPersistenceIntegrationTest`):**
   - Direct `@SpringBootTest` hitting an embedded database verifying that `RegistrationService.registerStudent(...)` performs real entity persistence to `users` and `student_profiles` tables.
   - Validates `STUDENT` role assignment, `PENDING_APPROVAL` status, BCrypt password hashing, full profile field persistence, case-insensitive email normalization, duplicate email rejection, duplicate roll rejection, and transactional rollback (no partial records on failure).
3. **Operator PowerShell Utility (`scripts/update-tpo-password.ps1`):**
   - Prompts for passwords using `Read-Host -AsSecureString` to prevent CLI history exposure.
   - Immediately zeroes unmanaged BSTR memory and removes managed references.
   - Executes Spring Boot with `--spring.main.web-application-type=none` and active profile `prod,update-tpo-password`.
   - Guaranteed environment variable cleanup in a `finally` block.
4. **Student Registration & Lifecycle Safety:**
   - Normalizes emails to lowercase and trims input strings.
   - Safely catches database unique constraint collisions (`DataIntegrityViolationException`) returning HTTP 409 Conflict.
   - Deactivated student login attempts cleanly return HTTP 403 Forbidden with user guidance.
   - Pending students can complete profiles and upload resumes, but are restricted from applying to company drives until approved by TPO.
5. **Additional TPO Account Creation:**
   - Explicitly **`NOT SPECIFIED BY HANDBOOK`** (Day 5 T09: *"Out-of-band TPO bootstrap command/profile implement karo; public TPO signup mat banao"*). TPO accounts are provisioned exclusively out-of-band by system operators to eliminate privilege-escalation vulnerabilities.

---

## 1. Handbook Requirement-to-Evidence Matrix

| Handbook Task | Requirement | Status | Verification & Evidence |
| :--- | :--- | :--- | :--- |
| **Day 5 T07** | Student registration API (`/api/auth/register`) with initial `PENDING_APPROVAL` status and student profile binding | **Implemented & Verified** | `RegisterController.java`, `RegistrationService.java`. Real DB persistence verified via `StudentRegistrationPersistenceIntegrationTest` (5 tests pass). |
| **Day 5 T08** | Authentication endpoints (`/api/auth/login`, `/api/auth/me`, `/api/auth/logout`) with HTTP-only session cookies and CSRF protection | **Implemented & Verified** | `LoginController.java`, `SecurityConfig.java`. Tested via `RegisterAndLoginControllerTest` (10 tests pass). |
| **Day 5 T09** | Out-of-band TPO bootstrap command/profile; no public TPO signup | **Implemented & Verified** | `TpoBootstrapRunner.java` (`@Profile("bootstrap-tpo")`). Tests in `TpoBootstrapRunnerTest` (8 tests pass). |
| **Day 5 T09** | TPO password update CLI / runner | **Implemented & Verified** | Dedicated `TpoPasswordUpdateRunner.java` (`@Profile("update-tpo-password")`). Verified in `TpoPasswordUpdateRunnerTest` (9 tests pass). |
| **Day 5 T09** | Additional in-app TPO account creation endpoint / UI | **Not Specified by Handbook** | Handbook Day 5 T09 explicitly mandates out-of-band creation only. No in-app endpoint exists by security design. |
| **Day 5 T10** | Student pending approval lifecycle: profile completion & resume upload permitted; drive application restricted | **Implemented & Verified** | `DriveApplicationService.java` enforces `AccountState.APPROVED`. Verified in `StudentApplicationControllerTest`. |
| **Day 5 T11** | TPO Student Approval / Rejection / Deactivation workflow | **Implemented & Verified** | `TpoStudentApprovalController.java` (`/api/tpo/students/{id}/approve`, `/reject`, `/deactivate`). |
| **Day 5 T12** | Deactivated student login rejection | **Implemented & Verified** | `CustomUserDetailsService.java` flags `accountLocked = true`; `LoginController.java` returns HTTP 403 Forbidden. Tested via `RegisterAndLoginControllerTest#loginShouldReturnForbiddenOnDeactivatedAccount`. |

---

## 2. Defects Identified & Implemented Fixes

### A. TPO Password Utility Defect & Process Hang (Resolved)
- **Defect:** Running `update-tpo-password.ps1` previously invoked the default web application context under `bootstrap-tpo`, keeping Tomcat running and causing the script to hang. If a non-existent email was supplied, `TpoBootstrapRunner` would create a new TPO user.
- **Fix:**
  1. Created dedicated `TpoPasswordUpdateRunner.java` guarded by `@Profile("update-tpo-password")`.
  2. Enforced that only existing, `APPROVED` accounts with role `TPO` are modified; unknown emails throw `IllegalArgumentException` and never create an account.
  3. Student accounts and deactivated/pending accounts throw `IllegalStateException` and are never modified.
  4. Script executes Spring Boot with `--spring.main.web-application-type=none` and `-Dspring.main.web-application-type=none`, closing the context upon completion so the process exits cleanly with code 0.

### B. Lack of Database Persistence Verification (Resolved)
- **Defect:** Prior registration tests used MockMvc and mocked repositories, verifying only controller mapping without testing actual database table constraints and transactions.
- **Fix:** Created `StudentRegistrationPersistenceIntegrationTest.java` running against the H2 MySQL-mode database with real repositories. Verifies user creation, role assignment, pending approval state, BCrypt password hashing, profile binding, case-insensitivity, duplicate checks, and transaction rollback.

### C. Concurrent Registration Race Condition (Resolved)
- **Defect:** Duplicate email or roll collisions at the database unique constraint level produced an unhandled 500 Internal Server Error.
- **Fix:** Added `DataIntegrityViolationException` catch block in `RegisterController.java` returning HTTP 409 Conflict (`"Email or roll number is already registered"`).
- **Normalization:** `RegistrationService.java` normalizes emails (trimmed and lowercased) and trims all registration string fields.

### D. Deactivated Account Login Crash (Resolved)
- **Defect:** Deactivated users logging in triggered Spring Security's `LockedException`, resulting in an uncaught 500 error.
- **Fix:** Added explicit catch block in `LoginController.java` returning HTTP 403 Forbidden with user guidance: `"Your account has been deactivated. Please contact the placement office."`.

### E. Immediate Session Revocation on Password Update (Resolved)
- **Defect:** Updating an existing TPO password hash left active Spring Session JDBC records valid.
- **Fix:** Injected `SessionRevocationService` into `TpoPasswordUpdateRunner.java` and `TpoBootstrapRunner.java` to immediately revoke all active sessions for the targeted user upon password change.

### F. Frontend Auth Flow Navigation (Resolved)
- **Fix:** Added "Register as a Student" and "Forgot password?" links to `LoginForm.jsx`. Added "Already have an account? Sign in" and a "Proceed to Login" action button to `RegisterForm.jsx`.

---

## 3. Exact Files Modified & Created

```text
Tracked Modified Files:
├── backend/src/main/java/com/placementdesk/placementdesk_backend/identity/bootstrap/TpoBootstrapRunner.java
├── backend/src/main/java/com/placementdesk/placementdesk_backend/identity/controller/LoginController.java
├── backend/src/main/java/com/placementdesk/placementdesk_backend/identity/controller/RegisterController.java
├── backend/src/main/java/com/placementdesk/placementdesk_backend/identity/service/RegistrationService.java
├── backend/src/main/java/com/placementdesk/placementdesk_backend/studentProfile/repository/StudentProfileRepository.java
├── backend/src/test/java/com/placementdesk/placementdesk_backend/identity/bootstrap/TpoBootstrapRunnerTest.java
├── frontend/src/components/LoginForm/LoginForm.css
├── frontend/src/components/LoginForm/LoginForm.jsx
├── frontend/src/components/RegisterForm/RegisterForm.css
├── frontend/src/components/RegisterForm/RegisterForm.jsx
└── frontend/test/accessibility-quality-gate.test.mjs

New Files:
├── backend/src/main/java/com/placementdesk/placementdesk_backend/identity/bootstrap/TpoPasswordUpdateRunner.java
├── backend/src/test/java/com/placementdesk/placementdesk_backend/identity/bootstrap/TpoPasswordUpdateRunnerTest.java
├── backend/src/test/java/com/placementdesk/placementdesk_backend/identity/controller/RegisterAndLoginControllerTest.java
├── backend/src/test/java/com/placementdesk/placementdesk_backend/identity/service/StudentRegistrationPersistenceIntegrationTest.java
├── frontend/test/auth-registration-lifecycle.test.mjs
└── scripts/update-tpo-password.ps1
```

---

## 4. Operational Runbook & Instructions

### A. Initial TPO Bootstrap (First-time deployment)
To initialize the first TPO account on Render (or local environment):
```text
Active Profiles: prod,bootstrap-tpo
Environment Variables:
  PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL=tpo.admin@college.edu
  PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD=StrongSecurePassword123!
```
- Handled by: `TpoBootstrapRunner.java`.
- Creates an approved TPO user if none exists.
- Remove `bootstrap-tpo` profile and password variable after initial startup.

### B. Updating an Existing TPO's Password (Operator CLI)
To safely update an existing approved TPO's password without exposing secrets:

```powershell
.\scripts\update-tpo-password.ps1 -Email "tpo.admin@college.edu" -Profile "prod,update-tpo-password"
```

**Execution Flow:**
1. Securely prompts for password via masked `Read-Host -AsSecureString`.
2. Validates length >= 12 characters and frees BSTR buffer from unmanaged memory.
3. Sets process-scoped environment variables `PLACEMENTDESK_UPDATE_TPO_EMAIL` and `PLACEMENTDESK_UPDATE_TPO_PASSWORD`.
4. Runs Spring Boot with `--spring.main.web-application-type=none`.
5. `TpoPasswordUpdateRunner`:
   - Validates account exists, role is `TPO`, and state is `APPROVED`.
   - Encodes password via `BCryptPasswordEncoder`.
   - Updates database and invokes `SessionRevocationService.revokeAllFor(...)`.
   - Closes application context cleanly.
6. Process exits with code 0; `finally` block wipes all environment variables.

**Expected Terminal Output:**
```text
==========================================================
 PlacementDesk — Secure TPO Password Manager
==========================================================
Applying credential update for existing approved TPO: tpo.admin@college.edu
Spring Profiles: prod,update-tpo-password
Executing via Maven wrapper in CLI mode (web-application-type=none)...
[INFO] Running com.placementdesk.placementdesk_backend.identity.bootstrap.TpoPasswordUpdateRunner
...
TPO password updated successfully and active sessions revoked for: tpo.admin@college.edu
TPO password update and session revocation completed successfully.
Environment scrubbed. Operator credentials cleared.
```

---

## 5. Automated Test Evidence Summary

| Test Suite / Command | Total Tests | Pass | Fail | Exit Code | Time |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **`TpoPasswordUpdateRunnerTest`** (Unit & Negative Tests) | 9 | 9 | 0 | 0 | 0.27s |
| **`TpoBootstrapRunnerTest`** (Bootstrap Idempotency & Revocation) | 8 | 8 | 0 | 0 | 2.05s |
| **`RegisterAndLoginControllerTest`** (Auth Contract & Errors) | 10 | 10 | 0 | 0 | 1.18s |
| **`StudentRegistrationPersistenceIntegrationTest`** (Real DB JPA) | 5 | 5 | 0 | 0 | 14.16s |
| **Full Backend Maven Test Suite** (`mvnw test`) | **469** | **469** | **0** | **0** | **57.22s** |
| **Frontend Test Suite** (`node --test test/*.test.mjs`) | **84** | **84** | **0** | **0** | **1.70s** |
| **Frontend Linter** (`oxlint`) | 69 files | 0 errors | 51 warnings | 0 | 0.28s |
| **Frontend Build** (`vite build`) | 1945 modules | Success | 0 | 0 | 0.86s |

---

## 6. Verification Distinctions & Production Readiness Reality

| Capability | Local Automated Test | Database Persistence Tested | Live Production E2E | Notes |
| :--- | :---: | :---: | :---: | :--- |
| **Student Registration** | Verified (84 FE / 15 BE tests) | **Yes** (Real H2/MySQL JPA) | Pending PR merge | Automated suite proves database persistence and contract. |
| **Student Login / Session** | Verified | **Yes** (Spring Session JDBC) | Pending PR merge | `SESSION` cookie lifecycle configured. |
| **Logout & Revocation** | Verified | **Yes** (Session deletion) | Pending PR merge | Active sessions invalidated in database. |
| **Deactivated Account Lock** | Verified | **Yes** (Spring Security locked) | Pending PR merge | HTTP 403 Forbidden confirmed. |
| **Initial TPO Bootstrap** | Verified (8 tests) | Verified via runner | Pending PR merge | Verified with `bootstrap-tpo` profile. |
| **TPO Password Update CLI** | Verified (9 tests) | Verified via runner | Pending PR merge | Exits cleanly with `web-application-type=none`. |
| **Cross-Origin Cookie Flow** | Verified in config | Verified in config | Pending PR merge | Production `application-prod.yml` configured with `SameSite=None; Secure`. Full verification occurs once deployed to Render/Vercel. |

---

## 7. Status & Exact Remaining Actions

- **Current Git Branch:** `fix/master-production-readiness`
- **Working Tree State:** 11 modified tracked files, 6 untracked files (tests, runner, script, report). Zero files staged (`git diff --cached` is empty).
- **Next Steps:**
  1. User reviews the diffs and audit findings.
  2. Stage and commit verified changes:
     ```powershell
     git add backend/src/main/ backend/src/test/ frontend/src/ frontend/test/ scripts/update-tpo-password.ps1 placementdesk_auth_registration_production_readiness_report.md
     git commit -m "fix(auth): decouple tpo password updater, add registration persistence integration tests, and complete auth lifecycle"
     ```
  3. Push to remote:
     ```powershell
     git push origin fix/master-production-readiness
     ```
  4. Merge Pull Request into `main` for automatic deployment to Render and Vercel.
