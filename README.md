# EngCoach

**An AI-assisted TOEIC Listening & Reading practice platform, built end to end with documented AI workflow, risk-based tests and an evidence-backed test report.**

EngCoach lets a learner practise TOEIC by Part (1 to 7), take a timed full Test, get automatic scoring with an AI-generated explanation for each wrong answer, and follow progress over time. It is the course project for **CS2028 (AI End to End)** at VKU, organised by course chapter: every chapter keeps the prompts used, the approved outputs and, from chapter 7 on, the evidence that the result was checked.

| | |
|---|---|
| Scope | TOEIC Listening and Reading only. Writing, Speaking and adaptive learning are not part of the project |
| Authors | Thuyan7 (An), thuynga-30 |
| Stack | Java 21, Spring Boot 3.3, MySQL (H2 in tests), React 18, Vite, Vitest, Playwright |
| Application | `chapter-06-ai-coding-pair-programming/taskflow-app/` |
| CI | GitHub Actions, 4 jobs: backend, backend on MySQL, frontend, end-to-end |
| Overall verification status | **Partial**, see [Verification status](#verification-status) |
| Licence | No licence file; academic coursework |

## Contents

1. [Demo video](#demo-video)
2. [Where to start](#where-to-start)
3. [Highlights](#highlights)
4. [Architecture](#architecture)
5. [Features and their status](#features-and-their-status)
6. [Quick start (local)](#quick-start-local)
7. [Tests](#tests)
8. [Verification status](#verification-status)
9. [Course deliverables by chapter](#course-deliverables-by-chapter)
10. [How AI was used and controlled](#how-ai-was-used-and-controlled)
11. [Project statistics](#project-statistics)
12. [Security and configuration](#security-and-configuration)
13. [Known limitations](#known-limitations)
14. [Repository structure](#repository-structure)
15. [Team workflow](#team-workflow)

## Demo video

[![EngCoach demo: a timed Part 1 test with exam-mode audio](chapter-09-ai-documentation-communication/media/engcoach-demo-poster.jpg)](chapter-09-ai-documentation-communication/media/engcoach-demo.mp4)

[Watch the demo (3 min 37 s, MP4, 15 MB)](chapter-09-ai-documentation-communication/media/engcoach-demo.mp4). Click the picture or the link; GitHub opens a player page. The recording shows, in order (times are approximate):

| Time | What is shown |
|---|---|
| 0:00 | Log in screen |
| 0:40 | A timed test: photo question, audio that can be played once ("Exam mode"), question navigator, A to D choices |
| 1:20 to 2:00 | Result review: audio script, your answer and the correct answer for each question, saving a word to your vocabulary from the text |
| 2:40 | Vocabulary list with filters (All, Learning, Learned, Starred) |
| 3:20 | Part 2 practice with the audio player, saved answer, Previous and Next, **Submit for grading** |

Features that only exist in the app and are not shown (progress page, mistakes review, flashcards) are described in the [user guide](chapter-09-ai-documentation-communication/docs/user-guide.md).

## Where to start

| You are | Read |
|---|---|
| a learner | [User guide](chapter-09-ai-documentation-communication/docs/user-guide.md) |
| a developer | [Developer guide](chapter-09-ai-documentation-communication/docs/developer-guide.md), [backend README](chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend/README.md), [frontend README](chapter-06-ai-coding-pair-programming/taskflow-app/frontend/README.md) |
| a successor or reviewer | [Project handover](chapter-09-ai-documentation-communication/docs/project-handover.md), [test report](chapter-08-ai-for-software-testing/docs/test-report.md) |
| grading the course work | [Course deliverables by chapter](#course-deliverables-by-chapter) |

## Highlights

- **Complete AI-assisted lifecycle in one repository:** idea, requirements, design, architecture, implementation, review, testing and documentation, each with saved prompts and approved outputs.
- **Real product:** timed tests with server-side clock and auto-submit, automatic scoring, estimated TOEIC score, AI explanations that never affect the score, history, progress, mistakes, vocabulary and flashcards.
- **Contract-first API:** `openapi.yaml` is the contract and a contract test keeps the code aligned with it; errors follow RFC 9457.
- **Risk-based testing with evidence:** 14 planned tests all covered, one real defect found and fixed (passwords over 72 bytes were silently cut by BCrypt), and an honest test report that separates observed results from CI-only results.
- **Honest status:** the documents label what was Observed, taken from CI, Blocked, Not run or Not verified instead of claiming a pass.

## Architecture

```mermaid
flowchart LR
    B["Browser: React SPA (Vite)"] -->|"JSON over HTTP, JWT"| A["Spring Boot API (monolith)"]
    A -->|JDBC| D[("MySQL")]
    A -->|"wrong-answer explanations only, server side"| L["Anthropic API"]
```

Key decisions are recorded as ADRs in `chapter-05-ai-for-software-design-architecture/docs/decisions/`: database ([ADR-001](chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-001-database-choice.md)), monolith ([ADR-002](chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-002-monolith-vs-services.md)), a single 3-hour JWT with no refresh token ([ADR-003](chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-003-jwt-expiry-strategy.md)) and the AI provider used only on the server ([ADR-004](chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-004-ai-provider.md)). The full design is in the [developer guide](chapter-09-ai-documentation-communication/docs/developer-guide.md).

## Features and their status

| Feature | Status |
|---|---|
| Registration, login, forgot and reset password (JWT) | Done; reset email delivery **Not implemented** (token is printed in the log of the `dev` profile only) |
| Test catalog, practice by Part, timed Full Test, auto-save, auto-submit | Done |
| Exam mode: server-side countdown, audio that can be played once | Done |
| Automatic scoring and estimated TOEIC score (5 to 495 per section) | Done (linear estimate, not the official conversion) |
| AI explanation for each wrong answer | Done; needs `ANTHROPIC_API_KEY`; a provider failure never changes the score |
| History, score trend, accuracy per Part, delete attempt | Done |
| Mistakes review, vocabulary, flashcards, study streak | Done |
| Question generator tool (`tools/question-generator`) | Done as a tool; real generation with keys **Not run** |
| Deployment (Vercel, Railway) | **Not verified**; no deployment URL is recorded |
| Writing, Speaking, adaptive learning | **Not implemented**, out of scope |

## Quick start (local)

Requirements: JDK 21, Maven 3.x, Node.js 20 or later, MySQL 8.

Create the database once. The `dev` profile connects as `root` with password `1234`; if your MySQL root password is different, set `DB_PASSWORD` (and `DB_USERNAME` if needed) before starting the backend.

```sql
CREATE DATABASE engcoach;
```

```bash
# terminal 1: backend on http://localhost:8080 (dev profile: local password, sample data)
cd chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# terminal 2: frontend on http://localhost:5173
cd chapter-06-ai-coding-pair-programming/taskflow-app/frontend
npm ci
npm run dev
```

First run: the repository contains no pre-generated Tests, so the Test catalog is empty until you generate and import some. The `dev` profile loads the bundled question bank (`toeic-mock-bank.json`), but what the Practice page shows with only that data was **not verified** (no running app was available when this was written). To create Tests, follow `taskflow-app/tools/question-generator/README.md`: `python3 -m qgen.cli generate --tests 1 --mock --out out --work work` then `python3 -m qgen.cli publish --out out`, run from `tools/question-generator`, and restart the backend. `--mock` produces meaningless question text and is only for trying the app; a real run needs API keys.

Windows PowerShell: use backslashes in paths and quote the profile option as `"-Dspring-boot.run.profiles=dev"`. AI explanations need `ANTHROPIC_API_KEY`; without it they are reported as unavailable and scoring is unaffected. All variables are listed in the backend README.

## Tests

| Layer | Command | Where it runs |
|---|---|---|
| Backend (H2) | `mvn --batch-mode test` in the backend folder | locally and CI |
| Backend on MySQL (subset) | CI job `Backend persistence tests on MySQL` | CI only |
| Frontend | `npm ci && npm test` in the frontend folder | locally and CI |
| Frontend build | `npm run build` | locally and CI |
| End to end | `npx playwright test` in `taskflow-app/e2e` | CI only |

## Verification status

From the [test report](chapter-08-ai-for-software-testing/docs/test-report.md) (CI run on commit `66c1eca`, 2026-12-09), plus a local frontend run on 2026-12-10:

| Check | Result |
|---|---|
| Backend tests | 203 run, 0 failures, 0 errors, 0 skipped (CI) |
| Backend on MySQL | 8 run, 0 failures (CI) |
| Frontend tests | 30 files, 232 tests passed (CI and local) |
| Frontend build | succeeds (CI and local) |
| End-to-end journey | 1 scenario passed (CI) |
| Release gates G1 to G9 | none Not met; four rest on CI output alone |

**Overall status: partial.** The backend, MySQL and end-to-end commands could not run in the environment used to write the report, so they are CI results only. Known limitations accepted by the owner are listed in the [handover](chapter-09-ai-documentation-communication/docs/project-handover.md).

## Course deliverables by chapter

Every chapter keeps `docs/` (approved outputs) and `prompts/` (the prompts that produced them; chapter 5 uses `prompt/`).

| Chapter | Prompts | Approved outputs and evidence |
|---|---|---|
| 01 AI in Software Engineering | [clarify-project-idea](chapter-01-ai-in-software-engineering/prompts/clarify-project-idea.prompt.md) | [project-brief](chapter-01-ai-in-software-engineering/docs/project-brief.md) |
| 02 Prompt Engineering | [build-project-context](chapter-02-prompt-engineering/prompts/build-project-context.prompt.md) | [project-context](chapter-02-prompt-engineering/docs/project-context.md) |
| 03 Requirements & Product Analysis | [create-product-requirements](chapter-03-ai-for-requirements-product-analysis/prompts/create-product-requirements.prompt.md), [review-product-requirements](chapter-03-ai-for-requirements-product-analysis/prompts/review-product-requirements.prompt.md), [create-feature-specification](chapter-03-ai-for-requirements-product-analysis/prompts/create-feature-specification.prompt.md) | [product-requirements](chapter-03-ai-for-requirements-product-analysis/docs/product-requirements.md), [feature-specification](chapter-03-ai-for-requirements-product-analysis/docs/feature-specification.md) |
| 04 Product Design | [create-product-design-brief](chapter-04-ai-for-product-design/prompts/create-product-design-brief.prompt.md), [explore-interface-directions](chapter-04-ai-for-product-design/prompts/explore-interface-directions.prompt.md), [critique-and-select-interface](chapter-04-ai-for-product-design/prompts/critique-and-select-interface.prompt.md), [build-interactive-prototype](chapter-04-ai-for-product-design/prompts/build-interactive-prototype.prompt.md), [review-interactive-prototype](chapter-04-ai-for-product-design/prompts/review-interactive-prototype.prompt.md) | [product-design-brief](chapter-04-ai-for-product-design/docs/product-design-brief.md), [product-design](chapter-04-ai-for-product-design/docs/product-design.md), [three concepts](chapter-04-ai-for-product-design/design/concepts/), [prototype](chapter-04-ai-for-product-design/prototype/index.html) |
| 05 Software Design & Architecture | [create-systerm-context](chapter-05-ai-for-software-design-architecture/prompt/create-systerm-context.prompt.md), [design-software-architecture](chapter-05-ai-for-software-design-architecture/prompt/design-software-architecture.prompt.md), [review-software-architecture](chapter-05-ai-for-software-design-architecture/prompt/review-software-architecture.prompt.md) | [software-architecture](chapter-05-ai-for-software-design-architecture/docs/software-architecture.md), [architecture-review](chapter-05-ai-for-software-design-architecture/docs/architecture-review.md), [openapi.yaml](chapter-05-ai-for-software-design-architecture/design/openapi.yaml), [data-model](chapter-05-ai-for-software-design-architecture/design/data-model.mmd), [system-context](chapter-05-ai-for-software-design-architecture/design/system-context.mmd), ADR-001 to ADR-004 |
| 06 AI Coding & Pair Programming | [plan-implementation](chapter-06-ai-coding-pair-programming/prompts/plan-implementation.prompt.md), [implement-slice](chapter-06-ai-coding-pair-programming/prompts/implement-slice.prompt.md), [implement-backend-slice](chapter-06-ai-coding-pair-programming/prompts/implement-backend-slice.prompt.md), [implement-frontend-slice](chapter-06-ai-coding-pair-programming/prompts/implement-frontend-slice.prompt.md) | [implementation-plan](chapter-06-ai-coding-pair-programming/docs/implementation-plan.md), [the application](chapter-06-ai-coding-pair-programming/taskflow-app/) |
| 07 Refactoring & Code Review | [review-codebase](chapter-07-ai-refactoring-code-review/prompts/review-codebase.prompt.md), [investigate-runtime-failure](chapter-07-ai-refactoring-code-review/prompts/investigate-runtime-failure.prompt.md), [refactor-accepted-findings](chapter-07-ai-refactoring-code-review/prompts/refactor-accepted-findings.prompt.md), [review-ui-ux-alignment](chapter-07-ai-refactoring-code-review/prompts/review-ui-ux-alignment.prompt.md) | [code-review-and-refactoring](chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md), [screenshots](chapter-07-ai-refactoring-code-review/evidence/p7.4/) |
| 08 AI for Software Testing | [design-test-suite](chapter-08-ai-for-software-testing/prompts/design-test-suite.prompt.md), [edge-case-matrix](chapter-08-ai-for-software-testing/prompts/edge-case-matrix.prompt.md), [implement-risk-based-tests](chapter-08-ai-for-software-testing/prompts/implement-risk-based-tests.prompt.md), [run-tests-and-record-evidence](chapter-08-ai-for-software-testing/prompts/run-tests-and-record-evidence.prompt.md) | [test-strategy](chapter-08-ai-for-software-testing/docs/test-strategy.md), [test-report](chapter-08-ai-for-software-testing/docs/test-report.md), [outcome](chapter-08-ai-for-software-testing/docs/chapter-08-outcome.md), [evidence files](chapter-08-ai-for-software-testing/evidence/) |
| 09 Documentation & Communication | [write-documentation-set](chapter-09-ai-documentation-communication/prompts/write-documentation-set.prompt.md), [review-handover](chapter-09-ai-documentation-communication/prompts/review-handover.prompt.md) | [user-guide](chapter-09-ai-documentation-communication/docs/user-guide.md), [developer-guide](chapter-09-ai-documentation-communication/docs/developer-guide.md), [project-handover](chapter-09-ai-documentation-communication/docs/project-handover.md), [review record](chapter-09-ai-documentation-communication/evidence/p9.2-clean-reader-review.md), [outcome](chapter-09-ai-documentation-communication/docs/chapter-09-outcome.md), [demo video](chapter-09-ai-documentation-communication/media/engcoach-demo.mp4) |

## How AI was used and controlled

- **Saved prompts:** every step has its prompt under `prompts/`. The chapter 8 and 9 prompts are saved exactly as given.
- **Human approval gate:** an AI output becomes canonical only after the owner approves it; decisions are written in the documents (ADRs, decisions ND1 to ND6 in the test strategy).
- **Roles:** the AI acts as author (PRIMARY) or auditor (REVIEW GATE) as each prompt defines; reviews are done before documents are saved.
- **Evidence over summaries:** status claims come from observed command output. An independent review compared the chapter 8 report with raw CI logs before approval, and the chapter 9 documents were checked by following them in a fresh clone.
- **Defects are reported first:** when a test exposed a real defect (E6, passwords over 72 bytes), work stopped, the owner decided, and only then was the fix made.
- **No secrets:** keys come from environment variables; CI uses throwaway values.

## Project statistics

From `git` and the GitHub API on 2026-12-11 (they grow with each commit):

| Measure | Value | How to reproduce |
|---|---|---|
| Period | 2026-09-10 to 2026-12-11 | `git log --format=%ad --date=short` |
| Commits | 452 | `git log --oneline \| wc -l` |
| Pull requests | 84 | GitHub, Pull requests tab |
| Commits by identity | owner account Thuyan7: 199; thuynga-30: 64; the Claude agent working in the owner's sessions: 189 | `git shortlog -sne` (identities with the same email are added together) |
| Automated tests | 203 backend, 8 on MySQL, 232 frontend, 1 end-to-end scenario | [test report](chapter-08-ai-for-software-testing/docs/test-report.md) |

## Security and configuration

- The backend refuses to start outside the `dev` profile without `DB_PASSWORD` and a `JWT_SECRET` of 32 or more characters.
- The `dev` profile has a public development JWT secret and a weak database password. It is for local use only.
- The AI provider key `ANTHROPIC_API_KEY` is read from the environment, used only on the server, and never needed for scoring.
- Passwords are hashed with BCrypt; passwords over 72 bytes are rejected with 422.
- Every attempt is scoped to its owner; another user's attempt returns 403.
- No real keys, passwords or personal data are committed.

## Known limitations

Accepted by the owner on 2026-12-10 (details in the [handover](chapter-09-ai-documentation-communication/docs/project-handover.md)):

- The reset-password page shows a generic message when the new password is too long.
- The vocabulary word lookup is not guarded against a real network call in automated tests.
- Surrounding spaces in an email, and a registration race between two letter cases, are not tested.
- `npm audit` findings in the frontend are not triaged.
- The end-to-end layer covers one scenario; the Test catalog, mock test, reset, vocabulary and mistakes flows are not driven end to end.
- Password reset email, deployment and a first-run set of Tests are not included (see the first-run note in the quick start).

## Repository structure

```
.github/workflows/engcoach-ci.yml                  CI: backend, backend on MySQL, frontend, end-to-end
chapter-01-ai-in-software-engineering/             Idea, problem, MVP scope
chapter-02-prompt-engineering/                     Project context for the AI
chapter-03-ai-for-requirements-product-analysis/   PRD and feature specification
chapter-04-ai-for-product-design/                  Design directions and prototype
chapter-05-ai-for-software-design-architecture/    Architecture, ADRs, data model, OpenAPI contract
chapter-06-ai-coding-pair-programming/             Implementation plan and the application (taskflow-app/)
chapter-07-ai-refactoring-code-review/             Review, refactoring, UI/UX review
chapter-08-ai-for-software-testing/                Test strategy, tests, test report
chapter-09-ai-documentation-communication/         User guide, developer guide, handover
```

Each chapter has `docs/` (approved outputs) and `prompts/` (the prompts that produced them; chapter 5 uses `prompt/`). Chapters 7 and 8 also have `evidence/`.

| Chapter | Main output (paths inside the chapter folder) |
|---|---|
| 01 | `docs/project-brief.md` |
| 02 | `docs/project-context.md` |
| 03 | `docs/product-requirements.md`, `docs/feature-specification.md` |
| 04 | `docs/product-design-brief.md`, `docs/product-design.md`, `design/`, `prototype/` |
| 05 | `docs/software-architecture.md`, `docs/architecture-review.md`, `design/openapi.yaml`, `design/data-model.mmd`, `docs/decisions/ADR-*.md` |
| 06 | `docs/implementation-plan.md`, `taskflow-app/` |
| 07 | `docs/code-review-and-refactoring.md`, `evidence/p7.4/` |
| 08 | `docs/test-strategy.md`, `docs/test-report.md`, `docs/chapter-08-outcome.md`, `evidence/` |
| 09 | `docs/user-guide.md`, `docs/developer-guide.md`, `docs/project-handover.md`, `docs/chapter-09-outcome.md`, `evidence/`, `media/` |

## Team workflow

One branch per task, merged by pull request after CI passes. CI runs on pushes to `main` and `feat/develop` and on pull requests that touch backend, frontend, e2e or the workflow file; documents-only changes do not trigger it.
