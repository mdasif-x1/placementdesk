# PlacementDesk Security Review & Authorization Boundary Audit (Day 27 — T53)

**Document Version:** 1.0  
**Audit Date:** 2026-10-30  
**Scope:** T53 Security Review — Authorization Boundaries, Insecure Direct Object Reference (IDOR) Mitigation, CSRF Enforcement, Private File Protections, and Secret Hygiene.  
**Test Suite Reference:** `backend/src/test/java/com/placementdesk/placementdesk_backend/security/SecurityAuthorizationMatrixTest.java` (30 test cases, 100% passing).

---

## 1. Executive Summary

PlacementDesk enforces role-based access control (RBAC), perimeter defenses, and tenant/user ownership validation across its modular monolith architecture. This security review documents the full endpoint authorization matrix, IDOR protection mechanisms, CSRF token handling for Single-Page Applications (SPAs), private asset authorization, and credential hygiene.

### Key Security Assurances
1. **Ownership Isolation (Anti-IDOR):** Students cannot access, tamper with, or download another student's profile, academic records, resume versions, job applications, interview schedules, calendar feeds, or placement offers.
2. **Strict Role Boundaries:** TPO-exclusive operational endpoints (drive publication, round progression, CSV imports, schedule publishing, offer issuance/withdrawal) unconditionally reject non-TPO callers with `403 Forbidden` or `401 Unauthorized`.
3. **Comprehensive CSRF Defense:** Cookie-based CSRF protection (`CookieCsrfTokenRepository.withHttpOnlyFalse()`) is enforced on all state-mutating HTTP methods (`POST`, `PUT`, `DELETE`, `PATCH`) with a dedicated SPA handshake endpoint (`/api/auth/csrf`) and automated header injection.
4. **Guarded File Access:** Resumes and calendar feeds require authenticated session context and strictly verified student ownership before payload delivery.
5. **Zero Secret Leakage:** No credentials, production API keys, or secrets are tracked in version control. All environment secrets are managed via environment variables with safe development defaults.

---

## 2. Comprehensive Endpoint Authorization Matrix

PlacementDesk defines three primary authorization tiers:
- **`ANONYMOUS` (Public):** Unauthenticated users.
- **`ROLE_STUDENT`:** Authenticated students whose accounts have been approved by the placement desk.
- **`ROLE_TPO`:** Authenticated Training and Placement Officers (Administrators).

| Module | Method | Endpoint Path | Allowed Roles | Ownership / Context Precondition | Unauthorized Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Auth** | `POST` | `/api/auth/register` | `ANONYMOUS`, `ALL` | None (Public registration) | 400 (if invalid) |
| **Auth** | `POST` | `/api/auth/login` | `ANONYMOUS`, `ALL` | Valid credentials & APPROVED status | 401 Unauthorized |
| **Auth** | `POST` | `/api/auth/logout` | `STUDENT`, `TPO` | Authenticated session | 401 Unauthorized |
| **Auth** | `GET` | `/api/auth/me` | `STUDENT`, `TPO` | Current authenticated session context | 401 Unauthorized |
| **Auth** | `GET` | `/api/auth/csrf` | `ALL` | Public CSRF handshake token retrieval | N/A (Always 200) |
| **Auth** | `POST` | `/api/auth/forgot-password` | `ANONYMOUS`, `ALL` | Public password reset trigger | 200 (Enumeration-safe) |
| **Auth** | `POST` | `/api/auth/reset-password` | `ANONYMOUS`, `ALL` | Valid reset token | 400 Invalid token |
| **Student Profile** | `GET` | `/api/student/profile` | `ROLE_STUDENT` | Must match authenticated student user | 401 / 403 Forbidden |
| **Student Profile** | `PUT` | `/api/student/profile` | `ROLE_STUDENT` | Must match authenticated student user | 401 / 403 Forbidden |
| **Student Academics**| `GET` | `/api/student/academics` | `ROLE_STUDENT` | Must match authenticated student user | 401 / 403 Forbidden |
| **Student Academics**| `POST` | `/api/student/academics/requests` | `ROLE_STUDENT` | Must match authenticated student user | 401 / 403 Forbidden |
| **Student Resumes** | `GET` | `/api/student/resumes` | `ROLE_STUDENT` | Scoped to authenticated user's resumes | 401 / 403 Forbidden |
| **Student Resumes** | `POST` | `/api/student/resumes` | `ROLE_STUDENT` | Uploads linked to authenticated student | 401 / 403 Forbidden |
| **Student Resumes** | `PUT` | `/api/student/resumes/{id}/active` | `ROLE_STUDENT` | Resume `{id}` must belong to caller | 404 / 403 Forbidden |
| **Student Resumes** | `GET` | `/api/student/resumes/{id}/download` | `ROLE_STUDENT` | Resume `{id}` must belong to caller | 404 / 403 Forbidden |
| **Student Drives** | `GET` | `/api/student/drives` | `ROLE_STUDENT` | Only returns `PUBLISHED` drives | 401 / 403 Forbidden |
| **Student Drives** | `GET` | `/api/student/drives/{id}` | `ROLE_STUDENT` | Drive `{id}` must be published/visible | 404 Not Found |
| **Student Apps** | `GET` | `/api/student/applications` | `ROLE_STUDENT` | Filtered strictly by authenticated student | 401 / 403 Forbidden |
| **Student Apps** | `POST` | `/api/student/drives/{id}/apply` | `ROLE_STUDENT` | Evaluates eligibility of caller | 400 / 403 Forbidden |
| **Student Apps** | `GET` | `/api/student/applications/{id}/timeline` | `ROLE_STUDENT` | Application `{id}` must belong to caller | 404 Not Found (IDOR-safe)|
| **Student Apps** | `POST` | `/api/student/applications/{id}/withdraw` | `ROLE_STUDENT` | Application `{id}` must belong to caller | 404 Not Found (IDOR-safe)|
| **Student Sched** | `GET` | `/api/student/schedules` | `ROLE_STUDENT` | Only caller's published allocations | 401 / 403 Forbidden |
| **Student Sched** | `GET` | `/api/student/schedules/calendar.ics` | `ROLE_STUDENT` | Generates ICS for caller's sessions | 401 / 403 Forbidden |
| **Student Offers** | `GET` | `/api/student/offers` | `ROLE_STUDENT` | Scoped to caller's recipient ID | 401 / 403 Forbidden |
| **Student Offers** | `POST` | `/api/student/offers/{id}/respond` | `ROLE_STUDENT` | Offer `{id}` recipient must be caller | 403 Forbidden (IDOR-safe)|
| **Student Notif** | `GET` | `/api/notifications` | `ROLE_STUDENT` | Scoped to authenticated student recipient| 401 / 403 Forbidden |
| **Student Notif** | `POST` | `/api/notifications/{id}/read` | `ROLE_STUDENT` | Notification `{id}` must belong to caller| 404 / 403 Forbidden |
| **Student Dash** | `GET` | `/api/student/dashboard/summary` | `ROLE_STUDENT` | Aggregated metrics for caller only | 401 / 403 Forbidden |
| **TPO Dashboard** | `GET` | `/api/tpo/dashboard/summary` | `ROLE_TPO` | Campus-wide operations overview | 401 / 403 Forbidden |
| **TPO Students** | `GET` | `/api/tpo/students` | `ROLE_TPO` | Verification & approval queue | 401 / 403 Forbidden |
| **TPO Students** | `POST` | `/api/tpo/students/{id}/approve` | `ROLE_TPO` | Administrative approval | 401 / 403 Forbidden |
| **TPO Students** | `POST` | `/api/tpo/students/{id}/reject` | `ROLE_TPO` | Administrative rejection | 401 / 403 Forbidden |
| **TPO Companies** | `GET` | `/api/tpo/companies` | `ROLE_TPO` | Campus recruiters & partnership registry | 401 / 403 Forbidden |
| **TPO Companies** | `POST` | `/api/tpo/companies` | `ROLE_TPO` | Recruiter profile registration | 401 / 403 Forbidden |
| **TPO Drives** | `GET` | `/api/tpo/drives` | `ROLE_TPO` | All drives (Draft, Published, Closed) | 401 / 403 Forbidden |
| **TPO Drives** | `POST` | `/api/tpo/drives` | `ROLE_TPO` | Placement drive creation | 401 / 403 Forbidden |
| **TPO Drives** | `POST` | `/api/tpo/drives/{id}/publish` | `ROLE_TPO` | Drive state transition | 401 / 403 Forbidden |
| **TPO Rounds** | `POST` | `/api/tpo/drives/{id}/rounds` | `ROLE_TPO` | Round sequencing | 401 / 403 Forbidden |
| **TPO Results** | `POST` | `/api/tpo/rounds/{id}/publish` | `ROLE_TPO` | Atomic candidate progression | 401 / 403 Forbidden |
| **TPO CSV Import**| `POST` | `/api/tpo/rounds/{id}/results/csv` | `ROLE_TPO` | Staged CSV bulk upload | 401 / 403 Forbidden |
| **TPO Scheduling**| `POST` | `/api/tpo/scheduling/rooms` | `ROLE_TPO` | Interview room provisioning | 401 / 403 Forbidden |
| **TPO Scheduling**| `POST` | `/api/tpo/scheduling/panels` | `ROLE_TPO` | Interview panel creation | 401 / 403 Forbidden |
| **TPO Scheduling**| `POST` | `/api/tpo/scheduling/allocations/publish` | `ROLE_TPO` | Schedule publication | 401 / 403 Forbidden |
| **TPO Offers** | `POST` | `/api/tpo/offers` | `ROLE_TPO` | Placement offer creation | 401 / 403 Forbidden |
| **TPO Offers** | `POST` | `/api/tpo/offers/{id}/withdraw` | `ROLE_TPO` | Administrative offer withdrawal | 401 / 403 Forbidden |
| **TPO Failed-Work**| `GET` | `/api/tpo/failed-work` | `ROLE_TPO` | Operational dead-letter & error queue | 401 / 403 Forbidden |
| **TPO Failed-Work**| `POST` | `/api/tpo/failed-work/{id}/retry` | `ROLE_TPO` | Background retry trigger | 401 / 403 Forbidden |

---

## 3. IDOR (Insecure Direct Object Reference) Protection Details

PlacementDesk eliminates IDOR vulnerabilities by rejecting blind primary-key lookups. Data access is filtered through caller identity derived from the authenticated `SecurityContext`:

### 3.1 Student Resumes & Private Files
- **Vulnerability Vector:** Student A attempts to access or download Student B's uploaded resume via `GET /api/student/resumes/{resumeId}/download`.
- **Mitigation:**
  ```java
  // StudentResumeService.java
  public ResumeDownloadUrlResponse createMyResumeDownloadUrl(Long resumeId, String userEmail) {
      StudentResume resume = resumeRepository.findByIdAndStudentProfile_User_Email(resumeId, userEmail)
          .orElseThrow(() -> new IllegalArgumentException("Resume not found for student"));
      ...
  }
  ```
- **Defense Result:** Query strictly filters on `studentProfile.user.email`. If `resumeId` belongs to another student, the service throws `IllegalArgumentException` which maps to `404 Not Found` (preventing ID enumeration).

### 3.2 Drive Applications & Timelines
- **Vulnerability Vector:** Student A attempts to inspect Student B's interview status or withdraw their application via `GET /api/student/applications/{id}/timeline`.
- **Mitigation:**
  ```java
  // DriveApplicationService.java
  if (!app.getStudent().getId().equals(student.getId())) {
      throw new IllegalArgumentException("Application not found for current student");
  }
  ```
- **Defense Result:** Direct object lookup validates ownership against the authenticated student. Unauthorized requests fail with `404 Not Found`, denying attacker visibility into application existence.

### 3.3 Interview Schedules & Calendar Feeds
- **Vulnerability Vector:** Student A attempts to scrape Student B's interview slot, panel details, or room information.
- **Mitigation:**
  ```java
  // SchedulingAllocationService.java
  if (!allocation.getStudent().getId().equals(student.getId())) {
      throw new AccessDeniedException("You are not authorized to view this interview allocation");
  }
  if (!allocation.isPublished()) {
      throw new AccessDeniedException("Interview schedule is not yet published");
  }
  ```
- **Defense Result:** Student queries filter strictly on student identity and draft/published visibility flags. Unpublished slots remain invisible to students even if allocated.

### 3.4 Placement Offers & Responses
- **Vulnerability Vector:** Student A attempts to accept or decline Student B's job offer via `POST /api/student/offers/{id}/respond`.
- **Mitigation:**
  ```java
  // OfferService.java
  if (!offer.getStudent().getId().equals(currentStudent.getId())) {
      throw new AccessDeniedException("Offer does not belong to the current student");
  }
  ```
- **Defense Result:** Rejects caller with `403 Forbidden` if the authenticated user is not the designated recipient.

---

## 4. CSRF Protection Architecture

PlacementDesk utilizes Spring Security 6's deferred CSRF token mechanism with SPA-compatible double-submit cookie patterns.

### 4.1 Configuration Pipeline
In `SecurityConfig.java`:
1. **Cookie Repository:** Configured with `CookieCsrfTokenRepository.withHttpOnlyFalse()`, rendering the cookie as `XSRF-TOKEN` so client-side JavaScript can read the token.
2. **SPA Request Handler:** Configured with `spaCsrfTokenRequestHandler()`, resolving both `_csrf` form attributes and the standard `X-XSRF-TOKEN` request header.
3. **Cookie Filter (`CsrfCookieFilter`):** Since Spring Security 6 defers CSRF token generation until accessed, a servlet filter accesses `CsrfToken.class.getName()` on every request, ensuring the `XSRF-TOKEN` cookie is generated and persisted during safe reads (`GET`).
4. **Public CSRF Endpoint:** `GET /api/auth/csrf` provides an explicit bootstrapping hook for frontend clients upon initial application launch.

### 4.2 Frontend Interceptor
In `frontend/src/main.jsx`:
- A global `window.fetch` interceptor intercepts all relative `/api/` mutating requests (`POST`, `PUT`, `DELETE`, `PATCH`).
- Parses document cookies for `XSRF-TOKEN`.
- Automatically injects `X-XSRF-TOKEN` into HTTP headers.
- If the token is not yet in cookies, pre-fetches `/api/auth/csrf` before proceeding with the mutating call.

### 4.3 Validation Matrix
- Mutating request without `X-XSRF-TOKEN` -> `403 Forbidden` (`Invalid CSRF Token`).
- Mutating request with valid `X-XSRF-TOKEN` -> `200 OK` / `201 Created`.
- Read-only request (`GET`, `HEAD`, `OPTIONS`) -> Processed without token requirement.

---

## 5. Private File Download Controls

All file access points within PlacementDesk are authenticated and mediated by backend services:
1. **Student Resumes:**
   - Supabase / S3 bucket keys are stored privately in MySQL (`resume_storage_key`).
   - Clients never receive permanent direct links to storage buckets.
   - Downloads go through `/api/student/resumes/{id}/download`, which verifies session identity, performs ownership validation, and generates a bounded short-lived signed URL or proxy stream.
2. **Calendar Export (`.ics`):**
   - Generated dynamically on request via `/api/student/schedules/calendar.ics`.
   - Bounded strictly to published allocations matching the caller's student ID.
3. **Applicant CSV Exports:**
   - Accessible only via `/api/tpo/drives/{id}/applicants/export` with `ROLE_TPO`.
   - Includes formula injection sanitization (escaping leading `=`, `+`, `-`, `@` characters).

---

## 6. Secret Hygiene & Environmental Security

An audit of repository files, configuration files, and environment templates verified the following:
1. **No Committed Secrets:**
   - `.env` files are ignored in root, `frontend/.env`, and `backend/.env`.
   - `application-local.yml` uses safe local default fallbacks (`placementdesk_local`, `localhost:1025`).
   - Production profile (`application-prod.yml`) relies exclusively on required runtime environment variables (`SPRING_DATASOURCE_URL`, `DB_PASSWORD`, `PLACEMENTDESK_SMTP_PASSWORD`, etc.) without hardcoded secrets.
2. **Audit Verification:**
   - `git status --ignored` verifies local note files and `.env` files are tracked by `.gitignore`.
   - No private keys, JWT signing keys, or cloud storage secret keys exist in the repository tree.

---

## 7. Verification Test Suite

The test suite `com.placementdesk.placementdesk_backend.security.SecurityAuthorizationMatrixTest` validates all authorization boundaries:
- **IDOR Protection Tests:** 5 tests verifying cross-student isolation on profiles, resumes, applications, schedules, and offers.
- **Role Boundary Tests:** 7 tests verifying that Students cannot trigger TPO drive creation, round creation, result publishing, CSV imports, schedule publishing, or offer issuance.
- **Anonymous Perimeter Tests:** 4 tests verifying that unauthenticated requests to protected endpoints return `401 Unauthorized`.
- **CSRF Defense Tests:** 4 tests verifying that mutating endpoints reject requests lacking CSRF tokens, accept requests with valid CSRF tokens, and allow safe GET requests.
- **Private File Protection Tests:** 3 tests verifying ownership enforcement on resume downloads and calendar feeds.

**Summary:** 30 security tests run, 0 failures, 0 errors. All security gates are active and enforced.
