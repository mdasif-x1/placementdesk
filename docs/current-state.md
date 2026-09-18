# Current State

## Today completed
- Day 1 (T01+T02): Scope frozen, README/ADR/branching defined, backend
  (Spring Boot) + frontend (Vite React) bootstrapped with health check passing.
- Day 2 (T03+T04): MySQL Docker Compose + Flyway migration foundation
  (users, roles tables) wired and verified; responsive AppShell with design
  tokens built and tested at mobile/tablet/desktop widths.

## Verified
- Command/test: `docker compose up -d db`, backend run via IntelliJ,
  `GET /actuator/health` → UP, `SHOW TABLES` confirms roles/users/flyway_schema_history.
- Manual flow: Frontend AppShell renders correctly, nav responds to viewport.
- Responsive widths checked: 375px (mobile, hamburger nav), 768-1023px
  (tablet, icon-only sidebar), 1024px+ (desktop, full sidebar with labels).

## CI Status
- GitHub Actions workflow (`.github/workflows/ci.yml`) runs on every push/PR to `main`:
  backend `mvnw clean verify` (includes context-load test) + frontend `npm ci && npm run build`.
- Check status at: https://github.com/mdasif-x1/placementdesk/actions

## Known issue / carry forward
- Local MySQL service on this machine occupies port 3306; Docker MySQL
  runs on host port 3307 instead (see docs/db-conventions.md).
- Spring Boot 4.x requires explicit `spring-boot-starter-flyway` dependency
  alongside flyway-core/flyway-mysql for Flyway autoconfiguration to trigger.

## Next day start here
- Day 3: T05 + T06 (check handbook for exact scope).

## Latest good commit
- feat(ui): add responsive app shell and design tokens