# EngCoach

EngCoach is a web application for practising the TOEIC Listening & Reading test: practice by Part (1 to 7), take a timed full Test, get automatic scoring with an AI-generated explanation for each wrong answer, and follow your progress. It is the course project for CS2028 (AI End to End) at VKU, organised by course chapter.

Scope: TOEIC Listening and Reading only. Writing, Speaking and adaptive learning are not part of the project.

Authors: Thuyan7 (An), thuynga-30.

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

## How AI was used and controlled

Each step has a saved prompt. The owner approved every output before it became final, and decisions are written in the documents (ADRs, ND1 to ND6). Status claims come from observed command output, not from AI summaries; an independent review checked the chapter 8 report against raw CI logs. Defects found by tests were reported first and fixed only after the owner decided.

## Team workflow

One branch per task, merged by pull request after CI passes. CI runs on pushes to `main` and `feat/develop` and on pull requests that touch backend, frontend, e2e or the workflow file; documents-only changes do not trigger it.
