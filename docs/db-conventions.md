# Database Naming & Migration Conventions

## Naming
- Tables and columns: snake_case (e.g. `account_state`, `role_id`)
- Primary key: `id` (BIGINT AUTO_INCREMENT)
- Foreign key columns: `<referenced_table_singular>_id` (e.g. `role_id`)
- Unique constraints named: `uq_<table>_<column>`
- Foreign key constraints named: `fk_<table>_<referenced_table>`

## Audit fields (every table)
- `created_at`, `updated_at` — TIMESTAMP, auto-managed
- `created_by`, `updated_by` — actor tracking (nullable initially, wired as auth develops)

## Migration rules
- Never edit an already-applied/shared migration file. Create a new `V{n}__description.sql` instead.
- Prefer additive schema changes over destructive ones.
- Local port note: Docker MySQL runs on host port **3307** (3306 was taken by a local
  MySQL service on this machine), mapped to container port 3306.

## Spring Boot 4.x note
Spring Boot 4.x moved Flyway autoconfiguration out of `flyway-core` into a dedicated
module. `org.springframework.boot:spring-boot-starter-flyway` must be added explicitly
alongside `flyway-core` and `flyway-mysql`, or Flyway migrations silently never run.