# ADR 0001: Modular Monolith Architecture

## Status
Accepted

## Context
PlacementDesk handles tightly coupled, transactional workflows (apply, publish
results, schedule interviews, issue offers) for a single college. Distributed
systems (microservices, Kafka, Redis) would add operational complexity without
proportional benefit at this scale.

## Decision
Build PlacementDesk as a single Spring Boot application using Spring Modulith
style package boundaries — each module (identity, student-profile, resume,
company-drive, eligibility-application, round-results, scheduling,
placement-day, offers, notifications, dashboard-reporting, shared-kernel) owns
its own package, with explicit boundaries but no network hop between modules.

## Consequences
- Transactions stay ACID within a single DB — no distributed transaction/saga complexity.
- Deployment stays simple: one backend service, one frontend, one MySQL DB.
- Module boundaries must be enforced by discipline/conventions and code review, since
  there's no network isolation.
- Background/async work (CSV import, email, reminders) uses durable DB-backed job
  tables + Spring Scheduler instead of a message broker.