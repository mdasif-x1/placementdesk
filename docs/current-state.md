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
- Day 4 (T07+T08): Student registration (validated DTO, BCrypt password
  hashing, duplicate email/roll checks, PENDING_APPROVAL default state) and
  session-based login/logout/route-protection implemented end-to-end
  (backend + React frontend), including CORS config and AuthContext.

## Verified
- Command/test: Registration and login/logout/me tested via PowerShell
  Invoke-WebRequest and browser; logout correctly returns 401 on subsequent
  /me calls.
- Manual flow: Register -> pending approval message; Login -> dashboard;
  refresh retains session; logout -> redirected to login; direct
  /dashboard access while logged out redirects to /login.
- Responsive widths checked: Login/Register forms verified at tablet
  (768px) width; fixed an AppShell content overflow issue
  (`min-width: 0` on `.app-shell__content`).

## Known issue / carry forward
- Local MySQL service on this machine occupies port 3306; Docker MySQL
  runs on host port 3307 instead (see docs/db-conventions.md).
- Spring Boot 4.x requires explicit `spring-boot-starter-flyway` dependency
  for Flyway autoconfiguration to trigger (see docs/db-conventions.md).
- Backend runs on port **8081** locally (not default 8080) due to a port
  conflict with another local project.
- V1 migration had a typo (`create_at`/`create_by` instead of
  `created_at`/`created_by`); fixed via a new migration (V3), never editing
  the already-applied V1 file.
- Spring Security 7.x requires `.csrf(AbstractHttpConfigurer::disable)` and
  CORS must be explicitly configured for the Vite dev server origin
  (`http://localhost:5173`) with `allowCredentials: true`, or session
  cookies won't be sent cross-origin from fetch requests.

## Next day start here
- Day 5: check handbook for exact scope.

## Latest good commit
- feat(auth): implement session login and protected routes