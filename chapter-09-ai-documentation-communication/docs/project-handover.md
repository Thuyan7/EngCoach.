# EngCoach project handover

For a teammate or successor who takes over the project. Facts are labelled by how they were checked: **Observed** (a command was run and its output seen), **CI** (read from a CI log), **Read** (read in the repository), **Not run**, **Not implemented**, **Blocked**, **Not verified**. Related: [project README](../../README.md), [developer guide](developer-guide.md), [user guide](user-guide.md), [test report](../../chapter-08-ai-for-software-testing/docs/test-report.md).

Verified state: the code and configuration last changed at commit `66c1eca4a78b0bbfe5300f95ad5b325e5bc3a6af`. `git diff 66c1eca HEAD` over source, configuration and data files was empty on 2026-12-10; later commits changed documents only. Use `git log` for the current commit.

## 1. Current status

**Partial.** The application is implemented and tested for the approved MVP (TOEIC Listening and Reading). The backend, MySQL and end-to-end results rest on CI; the environment used to write these documents could not run them. No deployment was verified.

| Area | Status | Evidence |
|---|---|---|
| Registration, login, reset (without email delivery), JWT | Done, with the reset limit below | CI backend tests |
| Test catalog, Part practice, timed Full Test, auto-save, auto-submit | Done | CI backend and frontend tests; one end-to-end scenario on CI |
| Scoring and estimated TOEIC score | Done (linear estimate, not the official table) | CI backend tests |
| AI explanations for wrong answers | Done; unavailable without `ANTHROPIC_API_KEY`; real provider calls **Not run** | tests use a local fake server |
| History, progress, mistakes, delete | Done | CI |
| Vocabulary, flashcards, streak | Done (added after the PRD; see the PRD note below) | CI |
| Question generator (`tools/question-generator`) | Done as a tool; real generation **Not run** (needs keys, TTS) | 42 unit tests passed, Observed 2026-12-10 |
| Email delivery for password reset | **Not implemented** | |
| Deployment (Vercel, Railway) | **Not verified**; no URL or configuration in the repository | |
| Writing, Speaking, adaptive learning | **Not implemented**, out of scope | |

## 2. How to reproduce the verified state

| Check | Command | Result |
|---|---|---|
| Frontend tests | `cd chapter-06-ai-coding-pair-programming/taskflow-app/frontend && npm ci && npm test` | Observed 2026-12-10: 30 files, 232 tests passed |
| Frontend build | `npm run build` | Observed 2026-12-10: built |
| Generator tests | `cd .../tools/question-generator && python3 -m unittest discover -s tests -t .` | Observed 2026-12-10: 42 tests OK |
| Backend tests | `cd .../backend/engcoach-backend && mvn --batch-mode test` | CI 2026-12-09: 203 run, 0 failures. **Blocked** locally for the author (Maven Central unreachable) |
| MySQL subset | CI job `Backend persistence tests on MySQL` | CI: 8 run, 0 failures |
| End-to-end | CI job `End-to-end journey` | CI: 1 passed |

Re-run the CI check with `gh workflow run engcoach-ci.yml --ref main` or the Actions tab. Details and release gates: the test report (partial; gates G1 to G9, none "Not met").

## 3. Known limitations (accepted by the owner, 2026-12-10)

- O1: the reset-password page shows only a generic message when the new password is over 72 bytes.
- O2: the vocabulary word lookup calls two outside hosts; automated tests do not guard against a real network call there.
- O3: surrounding spaces in an email, and a registration race between two letter cases, are untested.
- O4: `npm audit` reports 9 vulnerabilities (2 critical); not examined. Observed 2026-12-09.

Also: passwords already stored before the 72-byte rule keep the silently cut version; accounts were not migrated.

## 4. Deferred review findings

From [code-review-and-refactoring.md](../../chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md):

- R7 foreign keys on core tables: deferred (indexes were added).
- U5 Dashboard misses parts of the approved component contract (greeting, avatar, recency): deferred.
- U6 no cue that the data belongs to the signed-in user: deferred.
- U8 narrow view (clipped link, small targets, 10 px labels): deferred; the most impact of the three.

## 5. Open risks

- Schema is managed by `ddl-auto: update`; there are no migrations. Any rename or drop needs manual care.
- The question bank contains AI-generated content; see `QUESTION_BANK_ATTRIBUTION.md` and `docs/question-bank.md`.
- AI provider cost and rate limits; one submit is capped by `ANTHROPIC_SUBMIT_BUDGET`.
- Free-tier hosting named in the architecture can run out of credit (not verified, since no deployment is recorded).
- A probe branch `probe/e6-long-password` may still exist on GitHub; delete it (housekeeping).
- The end-to-end layer covers one scenario; Test catalog, mock test, reset, vocabulary and mistakes flows are not driven end to end. Strategy section 11 lists the rest.

## 6. Document versus code conflicts found while writing these documents

| Document | Says | Code or repository says | Handling |
|---|---|---|---|
| `software-architecture.md` section 4 | routes start with `/api`, 12 endpoints | no `/api` prefix; 21 paths in `openapi.yaml` (adds streak, vocab, score, stats, retry) | the new guides follow the code and `openapi.yaml`; the architecture document was **not** changed |
| `software-architecture.md` section 3 | `Part` is an enum `PART1`..`PART7`; no `total_questions`, `audio_text` | the data model file and code carry more columns and use part names as strings | same |
| `taskflow-app/README.md` | CI has backend and frontend tests only; endpoint table lists 10 routes | CI has 4 jobs; routes are many more | superseded by the new READMEs; the old file is unchanged |
| product requirements | adaptive learning is out of scope | the Leitner flashcard order exists (owner decision, finding Q1) | recorded in `taskflow-app/README.md`; kept as an accepted addition |
| repository | `.idea` files for the backend are tracked in git | not needed | not changed |

## 7. Accepted decisions

ADR-001 database (MySQL): [ADR-001](../../chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-001-database-choice.md). ADR-002 monolith: [ADR-002](../../chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-002-monolith-vs-services.md). ADR-003 single 3-hour token: [ADR-003](../../chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-003-jwt-expiry-strategy.md). ADR-004 Anthropic server side: [ADR-004](../../chapter-05-ai-for-software-design-architecture/docs/decisions/ADR-004-ai-provider.md). Testing decisions ND1 to ND6: [test strategy section 14](../../chapter-08-ai-for-software-testing/docs/test-strategy.md).

## 8. What to do next (suggested, in order)

1. Run the backend tests and the MySQL subset on a machine with Maven Central and MySQL, and compare with the CI numbers above.
2. Decide on email delivery for password reset (needed for any real deployment).
3. Triage `npm audit` (O4) and the unguarded word lookup (O2).
4. Address U8 (narrow view) and, if wanted, R7 foreign keys.
5. Record a deployment (URL, variables, steps) once one exists.

## 9. Not verified in this handover

Starting the backend with MySQL; real AI calls; the question generator with real keys; any deployment; Windows PowerShell commands (written to match the existing README, not run).
