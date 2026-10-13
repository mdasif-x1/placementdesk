# PlacementDesk — Current State

## Day-wise progress
- Day 1 — T01+T02: Scope, architecture and repository setup.
- Day 2 — T03+T04: Database foundation and responsive UI shell.
- Day 3 — T05+T06: CI, deployment readiness, health checks and API docs.
- Day 4 — T07+T08: Registration, authentication and route protection.
- Day 5 — T09+T10: TPO account administration and password recovery.
- Day 6 — T11+T12: Student profile onboarding and academic verification.
- Day 7 — T13+T14: Academic corrections and private versioned resumes.
- Day 8 — T15+T16: Profile experience sections, TPO student detail, company administration and drive drafts.

## Day 8 verification status
- Frontend lint: 0 errors, 7 warnings.
- Frontend build: user reports successful completion.
- Manual checks reported: company creation, duplicate-company rejection, draft persistence after refresh, invalid deadline rejection and student access restriction.
- Backend tests previously reported successful.
- Before marking fully verified: confirm mobile/tablet/desktop layout and rerun tests if code changed.

## Known carry-forward
- Seven frontend lint warnings remain in AuthContext, UnsavedChangesContext, StudentResumesPage, TpoCompanyAdminPage, TpoAcademicCorrectionPage, TpoAcademicVerificationPage and TpoStudentAdminPage.
- Day 9: T17 drive lifecycle and T18 explainable eligibility.
- Day 10: T19 drive discovery and T20 applications.

## Verification commands
- Backend: from backend directory, `.\mvnw.cmd test`
- Frontend lint: from frontend directory, `npm run lint`
- Frontend build: from frontend directory, `npm run build`

## Git handover
- Working branch: feature/profile-polish-and-drive-drafts
- Intended Day 8 checkpoint: feat(drives): add company and drive drafts
- Review staged files and secrets before committing.
- Next target: Day 9 — T17+T18.
