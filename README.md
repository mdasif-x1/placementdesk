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

## Formatting
- Java: IntelliJ default formatter, 4-space indent, no external plugin for now.
- Frontend: Prettier (see `frontend/.prettierrc`), 2-space indent.

## Local Development
Backend: `cd backend` then run `PlacementdeskBackendApplication` from IntelliJ, or `.\mvnw.cmd spring-boot:run`
Frontend: `cd frontend && npm install && npm run dev`
DB: `docker compose up -d db` (available from Day 2)

## Environment Variables
- Backend: `DB_PASSWORD` (see `.env.example` at repo root)
- Frontend: `VITE_API_BASE_URL` (see `frontend/.env.example`) — points to the
  backend's base URL, different for local (`http://localhost:8081`) vs
  production (set at deploy time, Day 28+).

## Branching
- `main` — always deployable/tested state.
- `dev` — integration branch (optional if working solo).
- `feature/day-XX-short-name` — one branch per day's feature work.

## Resume Narrative
PlacementDesk — a modular monolith for college placement operations with
explainable eligibility, atomic applications, round result publishing, CSV
staging, conflict-safe interview scheduling, live placement-day board, offer
workflows, durable background jobs, responsive UI, and deployed
production-style infrastructure.