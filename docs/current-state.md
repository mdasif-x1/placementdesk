# Current State

## Today completed

- Day 1 (T01+T02): Scope frozen, README/ADR/branching defined, backend
  (Spring Boot) + frontend (Vite React) bootstrapped with health check passing.
- Day 2 (T03+T04): MySQL Docker Compose + Flyway migration foundation
  (users, roles tables) wired and verified; responsive AppShell with design
  tokens built and tested at mobile/tablet/desktop widths.
- Day 3 (T05+T06): GitHub Actions CI (backend test + frontend build) added
  and passing; Docker healthcheck, Actuator readiness/liveness probes,
  Swagger UI, and env variable documentation added.
- Day 4 (T07+T08): Student registration, BCrypt password hashing, duplicate
  email/roll checks, PENDING_APPROVAL state, session login/logout,
  route-protection, CORS and AuthContext implemented.
- Day 5 T09: TPO bootstrap, student account administration, approval,
  deactivation, reactivation, audit logging, session revocation and TPO
  frontend administration completed.

## T09 implementation

- TPO account is created through an out-of-band bootstrap runner.
- Public TPO signup is intentionally not available.
- Account states supported:
  - PENDING_APPROVAL
  - APPROVED
  - DEACTIVATED
- TPO student list API supports state filtering.
- TPO can approve, deactivate and reactivate student accounts.
- Every state change records:
  - actor user
  - target user
  - event type
  - reason
  - timestamp
- Deactivation revokes active Spring Session JDBC sessions.
- Deactivated users are blocked by Spring Security.
- TPO frontend contains:
  - student account table
  - state filters
  - state badges
  - approve/deactivate/reactivate actions
  - reason modal
  - responsive mobile/tablet/desktop layout

## Verified

- Backend Maven tests pass with BUILD SUCCESS.
- Frontend production build passes with `npm run build`.
- TPO bootstrap successfully creates an APPROVED TPO account.
- TPO login and `/api/auth/me` work with session authentication.
- Student list endpoint works with pending, approved and deactivated filters.
- Approve, deactivate and reactivate actions were manually verified.
- Audit rows were verified in MySQL with actor, target, event, reason and time.
- Deactivated student login is blocked with HTTP 403.
- Duplicate invalid state transitions return HTTP 409.
- Session revocation is enabled through Spring Session JDBC.
- H2 Spring Session cleanup warning was fixed in the test profile by disabling
  the cleanup scheduler for in-memory tests.
- Frontend TPO administration route works at responsive widths.

## Known issue / carry forward

- Placement drive/application endpoints are not implemented yet, so the
  pending-student "cannot apply to a drive" flow will be verified when the
  placement module is implemented.
- Local MySQL service uses port 3306; PlacementDesk Docker MySQL uses host
  port 3307.
- Backend runs on port 8081 locally.
- TPO bootstrap requires these environment variables:
  - PLACEMENTDESK_BOOTSTRAP_TPO_EMAIL
  - PLACEMENTDESK_BOOTSTRAP_TPO_PASSWORD
- Bootstrap credentials must never be committed to Git.
- T10 password recovery is not implemented yet.

## Exact run and test commands

### Backend

```powershell
cd backend
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run


## Day 5: T09 + T10 completed

### T09: TPO account administration

- Added out-of-band TPO bootstrap using environment variables.
- Added account states: `PENDING_APPROVAL`, `APPROVED`, `DEACTIVATED`.
- Added TPO student list API with state filters.
- Added approve, deactivate and reactivate operations.
- Added account audit logs with actor, reason and timestamp.
- Added session revocation for deactivated students.
- Added TPO frontend student administration table with state badges and actions.
- Verified pending, approved, deactivated and reactivated flows manually.

### T10: Password reset and session revocation

- Added password reset request endpoint with identical response for known and unknown emails.
- Added secure random reset token generation.
- Only SHA-256 token hash is stored in the database.
- Added token expiry and single-use protection.
- Added durable `email_jobs` table and encrypted email payload storage.
- Added scheduled email job processing with retry support.
- Added local Mailpit SMTP testing through Docker Compose.
- Added reset email link delivery and verified it manually.
- Added reset confirmation endpoint.
- Password change revokes the user's existing sessions.
- Added React reset password page at `/reset-password?token=...`.
- Verified successful reset and second-use rejection with HTTP 400.

### Verification commands

Backend:

```powershell
cd backend
.\mvnw.cmd clean test
