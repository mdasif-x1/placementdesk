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

## Verified
- Command/test: CI green on GitHub Actions (backend `mvnw clean verify`,
  frontend `npm run build`). Backend runs on port 8081 (8080 reserved by
  another local project) with MySQL healthcheck passing.
- Manual flow: Swagger UI reachable at `/swagger-ui/index.html`.
- Responsive widths checked: Day 2 (carried forward, no UI change today).

## Known issue / carry forward
- Local MySQL service on this machine occupies port 3306; Docker MySQL
  runs on host port 3307 instead (see docs/db-conventions.md).
- Spring Boot 4.x requires explicit `spring-boot-starter-flyway` dependency
  for Flyway autoconfiguration to trigger (see docs/db-conventions.md).
- Backend runs on port **8081** locally (not default 8080) due to a port
  conflict with another local project.

## Next day start here
- Day 4: check handbook for exact scope.

## Latest good commit
- chore: add docker and deploy readiness skeleton