# PlacementDesk

## Problem Statement
PlacementDesk is a single-college placement operations management system that
replaces spreadsheet/email-based placement coordination with a structured,
transactional workflow between students and the Training & Placement Office (TPO).

## Actors
- **Student** — registers, completes profile/academics/resume, browses published
  drives, sees eligibility reasons, applies, tracks application/result/schedule/offer.
- **TPO** — approves students, verifies academics, manages companies/drives,
  reviews eligibility-backed applications, publishes rounds/results, imports CSV
  results safely, builds interview schedules, runs the placement-day board,
  issues/revises/withdraws offers, monitors dashboards and failed-work queues.

## Modules
| Module | Responsibility |
| --- | --- |
| identity | Users, roles, sessions, approval, password reset, account state |
| student-profile | Student personal, academic and verification records |
| resume | Private resume versions, active resume choice, file reconciliation |
| company-drive | Companies, drive draft/publish/close/cancel/progress/complete |
| eligibility-application | Explainable eligibility and atomic student applications |
| round-results | Ordered rounds, manual and CSV result publication, corrections |
| scheduling | Panels, interviewers, rooms, availability, conflicts, schedules |
| placement-day | Check-in board, live status states |
| offers | Offer issue, accept/decline, revise, withdraw, history |
| notifications | Announcements, in-app notifications, reminders, durable jobs |
| dashboard-reporting | Student/TPO dashboards, failed-work queues, exports |
| shared-kernel | IDs, audit fields, errors, pagination, value objects |

## Architecture
Modular monolith (Spring Modulith style package boundaries) — chosen because
placement operations are tightly transactional and a single-college scale does
not need distributed system complexity.

## Non-Goals
- Accepted-offer CTC/package-based drive-blocking policy is **not implemented**.
  Compensation is display-only, never an eligibility blocker.
- No Kafka, Redis, Kubernetes, microservices, AI features, or a
  recruiter/company-facing portal.

## Tech Stack (summary)
Java 21, Spring Boot, MySQL 8.4 + Flyway, React (plain JS) + Vite, CSS Modules.
Full detail in `docs/tech-stack.md` (optional — or keep in handbook reference).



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




  # Current State

## Today completed
- Repo scaffolded, scope frozen (T01), backend/frontend bootstrap done (T02).

## Verified
- Command/test:
- Manual flow:
- Responsive widths checked:

## Known issue / carry forward
- None yet.

## Next day start here
- Day 2: T03 (DB foundation + Flyway) + T04 (Responsive UI shell).

## Latest good commit
- (fill after first push)


## Branching
- `main` — always deployable/tested state.
- `dev` — integration branch (optional if working solo, can skip and use main+feature).
- `feature/day-XX-short-name` — one branch per day's feature work.



## Resume Narrative
PlacementDesk — a modular monolith for college placement operations with
explainable eligibility, atomic applications, round result publishing, CSV
staging, conflict-safe interview scheduling, live placement-day board, offer
workflows, durable background jobs, responsive UI, and deployed
production-style infrastructure.

