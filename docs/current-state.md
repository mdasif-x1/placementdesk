# Current State

## Today completed

- Day 1 (T01+T02): Scope frozen, README/ADR/branching defined, backend
  (Spring Boot) and frontend (Vite React) bootstrapped with health check passing.
- Day 2 (T03+T04): MySQL Docker Compose and Flyway migration foundation
  (users, roles tables) wired and verified; responsive AppShell and design
  tokens built.
- Day 3 (T05+T06): GitHub Actions CI (backend test and frontend build) added
  and passing; Docker health check, Actuator readiness/liveness probes,
  Swagger UI, and environment-variable documentation added.
- Day 4 (T07+T08): Student registration, BCrypt password hashing, duplicate
  email/roll checks, `PENDING_APPROVAL` state, session login/logout,
  route protection, CORS, and AuthContext implemented.
- Day 5 (T09+T10): TPO administration, account approval/deactivation,
  audit logging, session revocation, and password recovery completed.
- Day 6 (T11): Student profile onboarding implemented; final verification
  is pending.

## T09: Student account administration

- TPO account is created through an out-of-band bootstrap runner.
- Public TPO signup is intentionally not available.
- Supported account states:
  - `PENDING_APPROVAL`
  - `APPROVED`
  - `DEACTIVATED`
- TPO student-list API supports state filtering.
- TPO can approve, deactivate, and reactivate student accounts.
- Account state changes record the actor, target user, event type, reason,
  and timestamp.
- Deactivation revokes active Spring Session JDBC sessions.
- Deactivated users are blocked by Spring Security.
- TPO frontend includes the student table, state filters, badges, actions,
  reason modal, and responsive layout.

## T10: Password recovery

- Added password-reset request and confirmation endpoints.
- Known and unknown emails receive the same reset-request response.
- Reset tokens are generated securely; only their SHA-256 hashes are stored.
- Tokens expire and can be used only once.
- Added durable email jobs with encrypted payloads and retry support.
- Added local Mailpit SMTP testing through Docker Compose.
- Password changes revoke the user's existing sessions.
- Added the React reset-password page at `/reset-password?token=...`.
- Successful reset and rejection of token reuse were manually verified.

## T11: Student profile onboarding

### Implemented

- Extended the existing `student_profiles` table through Flyway V8; no
  duplicate profile table was added.
- Added phone number, skills, GitHub/LinkedIn/portfolio links, profile state,
  and a profile-state index.
- Added student profile endpoints:
  - `GET /api/student/profile`
  - `PUT /api/student/profile/draft`
  - `POST /api/student/profile/submit`
- Profile ownership is resolved from the authenticated student's session.
- Drafts can be saved before required details are complete.
- Final submission validates required details and returns a completeness
  checklist.
- Added the multi-section profile form, manual draft save, final submission,
  server-error display, checklist, and unsaved-change warning.
- Added Dashboard profile progress and next required action.

### Manual verification completed

- Profile loads, and saved values remain after refresh.
- Draft save succeeds.
- Invalid phone, invalid URL, and incomplete final submission were rejected
  with HTTP `400 Bad Request`.
- Completing the required details allowed profile submission.
- Dashboard progress changed from 80% to 100% after the required phone number
  was completed.
- Unsaved sidebar navigation warning was checked.
- Profile layout was checked using the browser's device presets. The
  360 × 800 Samsung Galaxy A55 screenshot showed the page fitting the viewport.

### Final verification still pending

- [ ] Confirm Dashboard shows no required next action when all required fields
      are complete, even if optional skills or links are empty.
- [ ] Verify TPO cannot access the student profile route.
- [ ] Verify browser refresh/close warning for unsaved edits.
- [ ] Confirm validation errors give a useful field-specific message.
- [ ] Rerun backend tests and frontend lint/build after the latest changes.

### Known limitation

`StudentProfileService.requireCompleteForApplication(email)` provides a reason
for an incomplete or unsubmitted profile. The placement drive/application
workflow is not implemented yet, so this guard is not connected to an apply
endpoint and apply eligibility cannot yet be verified end to end.

## Previously verified

- Backend Maven tests passed with `BUILD SUCCESS`.
- Frontend production build passed with `npm run build`.
- TPO bootstrap created an approved TPO account.
- TPO login and `/api/auth/me` worked with session authentication.
- Student-list endpoint worked with pending, approved, and deactivated filters.
- Approve, deactivate, and reactivate actions were manually verified.
- MySQL audit rows contained actor, target, event, reason, and timestamp.
- Deactivated student login was blocked with HTTP `403`.
- Invalid state transitions returned HTTP `409`.
- Session revocation was enabled through Spring Session JDBC.
- H2 Spring Session cleanup warning was fixed in the test profile by disabling
  the cleanup scheduler for in-memory tests.
- TPO administration route was checked at responsive widths.

## Known issues and carry-forward items

- Placement drive/application endpoints are not implemented yet.
- Local MySQL uses port `3306`; PlacementDesk Docker MySQL uses host port `3307`.
- Backend runs locally on port `8081`.
- TPO bootstrap requires:
  - `PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL`
  - `PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD`
- Bootstrap credentials must never be committed to Git.
- T12 academic verification is the next planned package after T11 is verified.

## Exact run and test commands

Run backend and frontend servers in separate PowerShell terminals.

### Backend tests

```powershell
Set-Location 'C:\Users\MD ASIF\Projects\placementdesk\backend'
.\mvnw.cmd clean test
```

### Run backend

```powershell
Set-Location 'C:\Users\MD ASIF\Projects\placementdesk\backend'
.\mvnw.cmd spring-boot:run
```

### Frontend checks

```powershell
Set-Location 'C:\Users\MD ASIF\Projects\placementdesk\frontend'
npm run lint
npm run build
```

### Run frontend

```powershell
Set-Location 'C:\Users\MD ASIF\Projects\placementdesk\frontend'
npm run dev
```

## Git checkpoint

`feat(profile): add student profile onboarding`


## Day 6 — T12 Academic record verification

### Implementation status

Implemented; final verification pending.

### Completed implementation

- Academic submission ke liye `academic_records` current-state table add ki.
- Approved submissions ke liye immutable `verified_academic_snapshots` history add ki.
- Student academic submission par percentage, CGPA, backlog aur gap-year ranges validate hote hain.
- TPO ke liye paginated pending-review API aur approve/reject actions add kiye.
- Reject karne par reason mandatory hai; student ko dashboard aur academic page par dikhaya jaata hai.
- Har submission ka `submission_version` hai; JPA `@Version` concurrent record updates detect karta hai.
- Approval current submission version ka verified snapshot transaction mein create karta hai.
- Eligibility read model sirf current `VERIFIED` record ke matching snapshot ko return karta hai.
- Student academic page, TPO review page, protected routes aur role-based navigation add ki.

### API routes

- `GET /api/student/academics`
- `POST /api/student/academics`
- `GET /api/admin/academics/pending`
- `POST /api/admin/academics/{recordId}/approve`
- `POST /api/admin/academics/{recordId}/reject`

### Verification status

Verified.

### Automated verification

- Backend `.\mvnw.cmd clean test`: BUILD SUCCESS; 6 tests, 0 failures and 0 errors.
- Frontend `npm run lint`: 0 errors; 4 warnings remain.
- Frontend `npm run build`: successful.
- Pending academic record ko eligibility read se block karne wala service test pass.

### Manual verification

- Student submission TPO review queue mein dikhi.
- TPO rejection ke baad reason student dashboard par visible tha.
- Blank rejection reason submit karne par validation error aaya.
- CGPA `10.5` submit karne par validation error aaya.
- Rejected record resubmit karne par status `PENDING_VERIFICATION` hua.
- TPO approval ke baad status `VERIFIED` dikha.
- MySQL mein `academic_record_id = 1` ke snapshots `submission_version` 2 aur 3 mile; previous snapshot preserved raha.
- Student academic page aur TPO review page 390px, 768px aur 1280px widths par check kiye.

### Known limitation

Placement application workflow abhi implement nahi hai. `requireVerifiedAcademicForEligibility(email)` read method available hai; application eligibility flow banne par usse call karna hoga.

## Day 7 — T13 Academic corrections + T14 Private resume storage

### Implementation status

Implemented; final review and Git checkpoint pending.

### T13: Academic correction requests

- Student verified academic record ke liye proposed values aur correction reason submit kar sakta hai.
- TPO pending correction ko approve ya reason ke saath reject kar sakta hai.
- Approval par proposed academic values ka naya verified version/snapshot activate hota hai.
- Rejection par existing verified academic values active rehte hain; rejection reason student ko visible hota hai.
- Student correction history aur TPO review queue add ki gayi.

### T14: Private resume storage

- Resumes Supabase ke private `student-resumes` bucket mein upload hote hain.
- MySQL mein resume version, storage key, checksum, size aur uploader metadata store hota hai.
- Naya upload purane resume version ko overwrite nahi karta.
- Student apna active resume version select kar sakta hai.
- Download ownership check ke baad short-lived signed URL se hota hai.
- Orphaned database/storage entries ke reconciliation ke liye plan document add kiya gaya hai.
- Placement application workflow abhi nahi bana hai, isliye application snapshot mein active resume version store karna future integration hai.

### Verification results

- Backend: `.\mvnw.cmd clean test` — **BUILD SUCCESS**.
- Frontend: `npm run build` — **successful**.
- Frontend: `npm run lint` — **0 errors; 6 warnings**. Warnings existing context exports aur async loading effects se related hain.
- TPO ne V3 correction reject ki; student page par rejected status aur reason visible tha.
- Rejection ke baad pehle se verified academic values unchanged rahe.
- Resume upload se Version 1 aur Version 2 create hue; purana version retained raha.
- Active resume selection aur signed download manually verified.
- Doosre student ke account se resume download request par HTTP 403 mila; ownership protection verified.
- Involved pages ko 390px, 768px aur 1280px widths par manually check kiya; layout usable tha.

### Known limitations

- Placement application workflow nahi hai; application snapshot mein active resume version abhi record nahi hota.
- Storage reconciliation plan documented hai; automated reconciliation job implementation pending hai.

### Commands

Backend, repository root se:

```powershell
Set-Location .\backend
.\mvnw.cmd clean test