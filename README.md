# EngCoach

EngCoach is a web application for practising the TOEIC Listening & Reading test. A learner can practise by Part (1 to 7), take a full timed mock test, get automatic scoring with an AI-generated explanation for every wrong answer, and follow their progress over time.

The repository is the course project for **CS2028 (AI End to End)** at VKU. It is organised by course chapter, so each chapter shows one stage of an AI-assisted software process (idea, requirements, design, architecture, code, review, testing), together with the prompts used and the evidence that the result was checked.

| | |
|---|---|
| Authors | Thuyan7 (An), thuynga-30 |
| Stack | Java 21, Spring Boot 3.3, MySQL (H2 in tests), React 18, Vite, Vitest, Playwright |
| Application code | `chapter-06-ai-coding-pair-programming/taskflow-app/` |
| CI | GitHub Actions, `.github/workflows/engcoach-ci.yml` (4 jobs) |
| Current verified state | See [Verification status](#verification-status) |

## For reviewers: where to look

| Question | Where the answer is |
|---|---|
| What is the product and for whom? | `chapter-01.../docs/project-brief.md`, `chapter-03.../docs/product-requirements.md` |
| What exactly must it do? | `chapter-03.../docs/feature-specification.md` |
| How is it designed and why? | `chapter-05.../docs/software-architecture.md`, `docs/decisions/ADR-*.md`, `design/openapi.yaml`, `design/data-model.mmd` |
| What was built, in what order? | `chapter-06.../docs/implementation-plan.md`, `SLICE-*-NOTES.md` files |
| What was reviewed and refactored? | `chapter-07.../docs/code-review-and-refactoring.md` |
| How is quality proven? | `chapter-08.../docs/test-strategy.md`, `docs/test-report.md`, `evidence/` |
| Which prompts produced each output? | `prompts/` folder in every chapter (chapter 5 uses `prompt/`) |
| What did a chapter achieve? | `chapter-08.../docs/chapter-08-outcome.md` for chapter 8; the main output document of the other chapters |

## Repository structure

```
engcoach/
├── .github/workflows/engcoach-ci.yml                  CI: backend, backend on MySQL, frontend, end-to-end
├── chapter-01-ai-in-software-engineering/             Idea, problem, MVP scope
├── chapter-02-prompt-engineering/                     Project context for the AI
├── chapter-03-ai-for-requirements-product-analysis/   PRD and feature specification
├── chapter-04-ai-for-product-design/                  Design directions and interactive prototype
├── chapter-05-ai-for-software-design-architecture/    Architecture, ADRs, data model, OpenAPI contract
├── chapter-06-ai-coding-pair-programming/             Implementation plan and the application (taskflow-app/)
├── chapter-07-ai-refactoring-code-review/             Code review, refactoring, UI/UX review
└── chapter-08-ai-for-software-testing/                Test strategy, risk-based tests, test report
```

Chapters use the same convention: `docs/` holds the approved outputs, `prompts/` holds the prompts that produced them, `evidence/` (chapters 7 and 8) holds the proof that a result was checked.

### Application layout (`chapter-06-ai-coding-pair-programming/taskflow-app/`)

```
backend/engcoach-backend/   Spring Boot API
frontend/                   React single-page app
e2e/                        One Playwright end-to-end scenario
tools/question-generator/   Generates Tests, audio and images for the question bank
docs/                       Application notes
```

## Chapters at a glance

| Chapter | Focus | Main outputs |
|---|---|---|
| 01 AI in Software Engineering | Clarify idea, problem, users, MVP scope | `project-brief.md` |
| 02 Prompt Engineering | Give the AI a stable project context | `project-context.md` |
| 03 Requirements & Product Analysis | PRD and detailed feature specification | `product-requirements.md`, `feature-specification.md` |
| 04 Product Design | Three UI directions, one chosen, clickable prototype | `product-design-brief.md`, `product-design.md`, `design/`, `prototype/` |
| 05 Software Design & Architecture | Architecture, data model, API contract, decisions | `software-architecture.md`, `architecture-review.md`, `openapi.yaml`, ADRs |
| 06 AI Coding & Pair Programming | Slice-by-slice implementation of backend and frontend | `implementation-plan.md`, `taskflow-app/` |
| 07 Refactoring & Code Review | Review, runtime investigation, one pull request per accepted finding, UI/UX alignment | `code-review-and-refactoring.md`, `evidence/p7.4/` |
| 08 AI for Software Testing | Risk-based test strategy, edge-case matrix, tests, evidence-based report | `test-strategy.md`, `test-report.md`, `chapter-08-outcome.md`, `evidence/` |

## Product features

- Registration, login, forgot and reset password (JWT).
- Test catalog and practice by Part 1 to 7, using the real TOEIC screen format (photo questions, A to D or A to C choices, grouped questions for conversations, talks and passages, one audio player per group).
- Exam mode: countdown timer from the server clock, automatic submit at zero, audio that can be played once.
- Automatic grading, estimated TOEIC score (5 to 495 per section), AI explanation for each wrong answer (Anthropic), full review after submit.
- Progress page with accuracy per Part, weakest-Part suggestion, score trend chart, attempt history and deletion.
- Mistakes review, vocabulary and flashcards (secondary features).

## Architecture summary

- **Backend:** Spring Boot, JPA/Hibernate, Spring Security with JWT, errors as RFC 9457 problem+json. The API follows `chapter-05.../design/openapi.yaml`; the code is held to it by a contract test.
- **Database:** MySQL in production, H2 in memory for most tests (`ADR-001`). A subset of persistence tests runs on real MySQL in CI.
- **Authentication:** JWT with a 3 hour lifetime (`ADR-003`). Passwords are hashed with BCrypt; passwords over 72 bytes are rejected with 422 (found by testing, see chapter 8).
- **AI provider:** used only to explain wrong answers (`ADR-004`). A failure of the provider never changes a score. Automated tests never call it.
- **Frontend:** React 18 with React Router; Vite dev server proxies the API.

## Running the application

Requirements: JDK 21, Maven 3.9, Node.js 20 or later, MySQL 8 (create a database `engcoach`).

```bash
# Backend (dev profile supplies a local DB password, a development-only JWT secret and sample data)
cd chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Frontend (second terminal)
cd chapter-06-ai-coding-pair-programming/taskflow-app/frontend
npm ci
npm run dev
```

Outside the `dev` profile the backend stops at startup unless `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `JWT_SECRET` (32 or more characters) are set. Set `ANTHROPIC_API_KEY` to enable AI explanations; without it, explanations are reported as unavailable and scoring is unaffected.

## Running the tests

| Layer | Command (from the folder shown) | Where it runs |
|---|---|---|
| Backend, all tests (H2) | `mvn --batch-mode test` in `backend/engcoach-backend` | locally and in CI |
| Backend, MySQL subset | the CI job `Backend persistence tests on MySQL` | CI only (needs a MySQL service) |
| Frontend tests | `npm ci && npm test` in `frontend` | locally and in CI |
| Frontend build | `npm run build` in `frontend` | locally and in CI |
| End-to-end journey | `npx playwright test` in `e2e` (setup in `e2e/README.md`) | CI only |

The exact commands, evidence rules and release gates are in `chapter-08-ai-for-software-testing/docs/test-strategy.md`.

## Verification status

The figures below come from `chapter-08-ai-for-software-testing/docs/test-report.md` (commit `66c1eca`, CI run 48293829839, 2026-12-09) and are not re-measured by this README.

| Check | Result | Source |
|---|---|---|
| Backend tests | 203 run, 0 failures, 0 errors, 0 skipped | CI |
| Backend on MySQL (persistence subset) | 8 run, 0 failures | CI |
| Frontend tests | 30 files, 232 tests, all passed | CI and local |
| Frontend production build | succeeds | CI and local |
| End-to-end main journey | 1 scenario passed (Chromium) | CI |
| Release gates G1 to G9 | none Not met; G1, G4, G6, G7 rest on CI output alone; G4 and G5 are met by inference from class results | `test-report.md` section 4 |

**Overall status: partial.** The backend, MySQL and end-to-end commands could not be run in the environment used to write the report (Maven Central unreachable, no Docker), so those results are CI results only. The report records this openly; it does not claim a local pass.

### Known limitations (accepted by the owner, 2026-12-10)

- The reset-password page shows only a generic message when the new password is too long.
- The vocabulary word lookup calls two outside hosts and is not guarded against real network calls in tests.
- Surrounding spaces in an email, and a registration race between two letter cases, are not tested.
- `npm audit` findings in the frontend are not triaged.
- The end-to-end layer covers one scenario; the Test catalog, mock test, reset, vocabulary and mistakes flows are not driven end to end.

## How AI was used, and how its output was controlled

- Each step has a saved prompt under `prompts/` (chapter 8 notes where a prompt file is a reconstruction rather than the original text).
- Every output was approved by the owner before it became final; decisions are recorded in the documents (for example ND1 to ND6 in the test strategy, ADRs in chapter 5).
- Status claims come from observed command output, not from AI summaries. An independent reviewer checked the chapter 8 report against the raw CI logs before approval.
- Defects found while testing were reported first and fixed only after the owner decided (for example the 72-byte password limit).

## Team workflow

Work is done on a branch per task, merged by pull request after CI is green. Commits and pull request descriptions name the session that produced them. CI runs on pushes to `main` and on pull requests that touch backend, frontend, end-to-end or the workflow file (documents-only changes do not trigger it).
