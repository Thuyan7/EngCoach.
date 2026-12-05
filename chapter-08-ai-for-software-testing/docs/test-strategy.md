# EngCoach - Test Strategy

Step: P8.1 (Design the test suite). Plan-then-approve.

Status of this document: **approved by the project owner on 2026-12-05** (all five points in section 12). Nothing in this plan is implemented yet. No production code was changed and no test was written while drafting it. P8.2 implements the tests in section 5; the CI changes in section 12, point 3, are made in their own pull request.

Paths: `BE` = `chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend`, `FE` = `chapter-06-ai-coding-pair-programming/taskflow-app/frontend`.

## 1. Purpose, scope, and source precedence

Purpose: decide what to test, at which layer, and how to prove it, before P8.2 writes tests.

Scope: the approved MVP (Reading and Listening): registration, login, password reset, Part practice, timed mock test, submit and automatic scoring, AI-generated explanations for wrong answers, result, history, delete. Vocabulary, flashcards, streak and mistakes exist in the app (finding Q1 was kept by the owner) but are not MVP journeys; see section 11.

Source precedence: 1. the owner's newer decisions, 2. feature specification and PRD, 3. architecture, ADRs and `openapi.yaml`, 4. the review record (`code-review-and-refactoring.md`), 5. AI suggestions.

Principles:

- Fewer, meaningful tests over coverage numbers. No coverage percentage is a goal or a gate.
- Prove each risk at the lowest layer that can prove it.
- A new test must fail first for the intended reason, then pass (the P7.3 rule).
- Automated tests never call a real external AI service.

## 2. System under test and verified baseline

| Item | Fact | How it was verified |
|---|---|---|
| Backend | Java 21, Spring Boot 3.3.4, JPA, Spring Security with JWT, 36 test files | `pom.xml`, file listing |
| Backend tests | 178 tests, 0 failures, 0 errors, 0 skipped | CI run 46900676084 on main (commit b207291), job log line `Tests run: 178` |
| Test database | H2 in memory with `MODE=MySQL`, `ddl-auto: create-drop`; production uses MySQL | `BE/src/test/resources/application.yml` |
| Frontend | React 18, Vite, Vitest, JavaScript (not TypeScript) | `FE/package.json` |
| Frontend tests | 29 files, 230 tests, all pass | `npx vitest run` run on 2026-12-02 in the drafting environment |
| CI | GitHub Actions: backend job (`mvn test`) and frontend job (`npm test`, `npm run build`); runs on pull requests and pushes that touch `BE/**`, `FE/**` or the workflow file | `.github/workflows/engcoach-ci.yml` |
| Docker | Not available on the owner's machine (owner answer, 2026-12-05) | Owner |
| Browser E2E tooling | None in the repository today | Repository search |
| Maven in the drafting environment | Could not run (parent POM was not resolvable), so backend commands below are verified through CI only | Run attempt in this session |

## 3. Ranked risks

Score = impact (1 to 5) x likelihood (1 to 5). Priority: **P0** = score 10 or more, or a failure case in feature specification section 5 or 6 that loses or corrupts data; **P1** = 5 to 9; **P2** = 4 or less. Likelihood is a judgement and is the first thing the owner should challenge.

| ID | Risk | Impact | Likelihood | Score | Priority | Source |
|---|---|---|---|---|---|---|
| K1 | An attempt is lost or unusable when the time runs out (answers rejected or not graded) | 5 | 3 | 15 | P0 | Spec 5; R11 |
| K2 | The token expires in the middle of a test (access token lives 3 hours, a mock test lasts 2 hours, so a token that is already old at start can expire mid-test) | 4 | 3 | 12 | P0 | ADR-003; spec 5 |
| K3 | An AI failure blocks or changes scoring (provider error, rate limit, bad body, timeout) | 4 | 3 | 12 | P0 | Spec 6; R2 |
| K4 | Tests pass on H2 but the schema or constraints behave differently on MySQL | 4 | 3 | 12 | P0 | `LongTextColumnsTest` exists because of a MySQL-only TINYTEXT defect; R6, R7 |
| K5 | A wrong score (grading, unanswered counted wrong, the 5 to 495 scale) | 5 | 2 | 10 | P0 | Spec 6 |
| K6 | One user reads or changes another user's data (attempt, result, retry, delete, history, statistics, mistakes) | 5 | 2 | 10 | P0 | Spec 5 to 8 |
| K7 | The main journey breaks when frontend and backend run together (proxy, CORS, DTO shapes); today each side is tested only against a stand-in for the other | 5 | 2 | 10 | P0 | Gap found while drafting |
| K8 | Double submit grades twice or creates a second record | 4 | 2 | 8 | P0 (spec 6 failure case) | Spec 6; R10 |
| K9 | Answer save race or lost update | 4 | 2 | 8 | P1 | R6 |
| K10 | Correct answers, secrets or reset tokens leak | 4 | 2 | 8 | P1 | R3, L1 |
| K11 | Registration or login defects (duplicate email race, enumeration, timing) | 4 | 2 | 8 | P1 | R5, L4 |
| K12 | Client and server disagree on the remaining time | 3 | 3 | 9 | P1 | R11 |
| K13 | Code and `openapi.yaml` drift (endpoints, security requirements) | 3 | 3 | 9 | P1 | L2 |
| K14 | Result, history or chart stale or wrong after submit or delete | 3 | 2 | 6 | P1 | Spec 7, 8 |
| K15 | Accessibility regressions fixed in P7.4 return (contrast, focus, timer colours) | 2 | 3 | 6 | P1 | P7.4 |
| K16 | Vocabulary, flashcards, streak, mistakes defects | 2 | 2 | 4 | P2 | Q1 |

## 4. Risk to layer map

Layers: **U** unit, **A** API slice (`@SpringBootTest` with MockMvc), **P** persistence, **C** contract against `openapi.yaml`, **F** frontend interaction (Vitest and Testing Library), **E** one end-to-end scenario. Status: covered / partial / gap. "Existing" lists tests that already exist; the status is my reading of their names, not of their bodies, and P8.2 must confirm it before relying on it.

| Risk | Lowest proving layer | Existing | Status | New test (section 5) |
|---|---|---|---|---|
| K1 | A, F | `saveAnswer_afterMockTestExpires_returns409AndDoesNotPersist`, `saveAnswer_afterMockTestExpires_cannotOverwritePreviouslySavedAnswer`, `startingAgainAfterTheTimeRanOut_gradesTheOldAttemptAndOpensAFreshOne`; FE: "automatically submits a mock test when the server-computed time reaches zero", "retries automatically and shows the result once a retry succeeds" | partial: nothing named as a direct submit after the deadline | N1 |
| K2 | A, F | `JwtServiceTest.expiredToken_returnsEmpty`; FE: "401: ends the session and returns to Login", "an expired stored session (ADR-003, 3h) is discarded" | partial: no route-level test with an expired token, and no test that a learner can log in again and resume | N2, N3 |
| K3 | A | `submitAttempt_withWrongAnswer_setsExplanationUnavailableWithNoApiKeyConfigured`, `ExplanationTimeoutTest`, `retryExplanation_onUnavailableWrongAnswer_retriesAndReturns200` | partial: no test for provider 5xx, 429 or a malformed body | N6, N7 |
| K4 | P | `AnswerUniquenessTest`, `AttemptIndexesTest`, `LongTextColumnsTest`, `AuthRegistrationRaceTest` (on H2 only) | gap on real MySQL | N8 |
| K5 | U, A | `ToeicScoreEstimatorTest` (5), `submitAttempt_fullyAnsweredPartPractice_scoresCorrectly`, `submitAttempt_withUnansweredQuestion_countsItAsIncorrect`, `submitAttempt_mockTestAcrossMultipleParts_scoresAgainstTheWholeBank`, `MockTestScopeTest` | covered | none |
| K6 | A | 403 tests for get, save, submit, retry, result and delete; `listHistory_onlyReturnsCallersOwnAttempts` | partial: no test found by name that part-stats and mistakes exclude another user's attempts | N4, N5 |
| K7 | E | `learnerJourney.test.jsx` (frontend against a fetch stand-in) | gap | N9 |
| K8 | A | `submitAttempt_calledTwice_isIdempotentAndIgnoresAnswersSavedAfterFirstSubmit`, `ConcurrentSubmitTest.twoSimultaneousSubmits_gradeTheAttemptOnlyOnce`; FE: "an already-submitted attempt has no Submit button" | covered | none |
| K9 | P, A, F | `AnswerUniquenessTest`; FE: "re-answering sends the PUTs in the order the user made them" | covered | (K4 adds MySQL) |
| K10 | U, A | `QuestionViewTest`, `AttemptQuestionPayloadTest`, `ResetTokenLogTest`, `ProductionDefaultsTest` | covered | none |
| K11 | A | `AuthRegistrationTest`, `AuthRegistrationRaceTest`, `AuthLoginTest`, `LoginTimingTest`, `AuthPasswordResetTest` | covered | none |
| K12 | A, F | `getAttempt_onMockTest_returnsNonNullServerComputedRemainingSeconds`; FE: "shows the server-computed countdown for a mock test" | covered | none |
| K13 | C | `OpenApiContractTest` (endpoint parity, attempt types) | partial: it does not compare security requirements | N4 |
| K14 | A, F | `ProgressPage.test.jsx`, `deleteAttempt_onOwnSubmittedAttemptWithAnswers_cascadesToAnswersAndRemovesFromHistory` | covered | none |
| K15 | F | `buttonContrast`, `fadedTextContrast`, `focusRingContrast`, `focusVisible`, `timerColors`, `timerPulseContrast`, `TestPageSubmitFocus` tests | covered | none |
| K16 | A, F | `StreakApiTest`, `VocabApiTest`, `ReviewScheduleTest`, page tests | covered as is | none |

Feature coverage (every feature in the specification maps to at least one layer): 1 Registration, 2 Login, 3 Password reset: K11, K2 (A). 4 Part practice: K5, K7 (A, F, E). 5 Mock test: K1, K2, K12 (A, F). 6 Submit and grading: K3, K5, K8 (U, A). 7 History and chart: K6, K14 (A, F). 8 Delete: K6 (A).

## 5. New tests proposed (one per gap, nothing more)

| ID | Layer | What it proves | Risk |
|---|---|---|---|
| N1 | A | Submit after the server deadline still grades the answers already saved, and a late answer save is rejected (409) without changing the score. The service comment states that submit stays allowed after expiry; no test pins it. | K1 |
| N2 | A | A protected route called with an expired but correctly signed token returns 401 as an RFC 9457 problem, not a 500 or a redirect. | K2 |
| N3 | F | A 401 while saving an answer mid-test sends the learner to Login; after logging in again the same attempt resumes with the saved answers. | K2 |
| N4 | C | Table-driven from `openapi.yaml`: every operation that declares `bearerAuth` returns 401 without a token, and every operation without it is reachable anonymously. | K6, K13 |
| N5 | A | `GET /attempts/part-stats` and `GET /attempts/mistakes` never include another user's attempts (two users, one set of data each). | K6 |
| N6 | A | With the fake AI server answering 500, 429, an empty `content` array, and malformed JSON: submit still returns 200, the score and answers are unchanged, the affected items are `UNAVAILABLE`; after the fake recovers, retry sets the explanation and the score is unchanged. | K3 |
| N7 | A | Guard: in the test configuration the Anthropic key is blank and the base URL is not the real API unless a test points it at a local fake. This is what makes "no real AI call" checkable. | K3 |
| N8 | P | A CI job with a MySQL service container runs the persistence subset (`AnswerUniquenessTest`, `AttemptIndexesTest`, `LongTextColumnsTest`, `AuthRegistrationRaceTest`, `ConcurrentSubmitTest`) against MySQL. Needs a CI change (see section 12). | K4 |
| N9 | E | One Playwright scenario: register, log in, start Part practice, answer, submit, see the result, see the attempt in history. Backend uses the AI stub (blank key, so explanations are `UNAVAILABLE` and shown as such). Chromium only. Needs a CI change and a new tool (see section 12). | K7 |

Rejected on purpose: a unit test of the exact expiry second (the code reads `Instant.now()` directly, so it needs a clock refactor that is out of scope for a test step); additional scoring tests (K5 is already covered).

## 6. Fixtures and test data isolation

- Backend (existing pattern, new tests follow it): `@SpringBootTest` with in-memory H2 and `create-drop`. New tests create their own users with unique emails (for example a random suffix) and never depend on rows left by another class, because Spring may reuse one application context across classes.
- Time: tests create attempts with `startedAt` set in the past through the repository, so expiry needs no sleeping. New tests keep a margin of several seconds around the deadline to avoid flakiness.
- Questions: tests insert the few questions they need. They do not read the real question bank or the generated Tests.
- Frontend: the fetch stand-in `routeFetch` and the render helper in `FE/src/test/helpers.jsx`; `localStorage` is cleared in `beforeEach`. No test depends on another.
- E2E: a fresh user per run (unique email); on CI the MySQL service container is created for the run and thrown away after it. The scenario seeds its own Part 5 questions through the dev profile flag for sample questions, which defaults to `false` outside `dev`.
- No production data and no real secrets in any fixture.

## 7. AI explanation: stub strategy

The explanation service reads `engcoach.anthropic.api-key` (blank by default) and `engcoach.anthropic.base-url` (real API by default, "only changed in tests"). Therefore:

- Default test behavior with a blank key: no network call, items are `UNAVAILABLE`. Already tested.
- Behaviors that need a response: a local fake HTTP server (the technique already used by `ExplanationTimeoutTest`), configured through `base-url`. N6 extends it with error statuses, an empty body and malformed JSON.
- Tests assert the contract and the failure handling (status values, score unchanged, retry endpoint), never the generated text. A fake returns a fixed short string, and tests assert only that it is stored.
- N7 guards the configuration so a future test cannot reach the real API by accident.
- The vocabulary lookup (`WordLookupSource`) is already replaced with `@MockBean` in `VocabApiTest`.

## 8. Commands per layer

| Layer | Command (run from the folder shown) | Verified |
|---|---|---|
| Backend, everything (U, A, P, C) | `cd BE && mvn --batch-mode --no-transfer-progress test` | CI run 46900676084: 178 tests, 0 failures |
| One backend class | `cd BE && mvn --batch-mode -Dtest=ConcurrentSubmitTest test` | not run in the drafting environment (Maven could not resolve the parent POM) |
| Contract only | `cd BE && mvn --batch-mode -Dtest=OpenApiContractTest test` | same as above |
| Frontend, everything | `cd FE && npm ci && npm test` | `npx vitest run`: 29 files, 230 tests passed (2026-12-02) |
| Frontend production build | `cd FE && npm run build` | built successfully in this session |
| MySQL persistence subset (proposed N8) | `cd BE && mvn --batch-mode -Dtest='AnswerUniquenessTest,AttemptIndexesTest,LongTextColumnsTest,AuthRegistrationRaceTest,ConcurrentSubmitTest' -Dspring.datasource.url=jdbc:mysql://127.0.0.1:3306/engcoach_test -Dspring.datasource.username=root -Dspring.datasource.password=<ci-value> -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver -Dspring.jpa.database-platform=org.hibernate.dialect.MySQLDialect test` | **not verified**; whether the property overrides beat the test `application.yml` must be confirmed by the first CI run |
| E2E (proposed N9) | `cd e2e && npm ci && npx playwright test` | **not verified**; location and tool need approval |

Local runs need JDK 21, Maven and Node 20 or later. No Docker is needed for any local command; MySQL and E2E run only on CI.

## 9. Evidence to record

For every gate run and every new test, record in `chapter-08-ai-for-software-testing/evidence/`:

- the command, the date, and the commit hash;
- the result line (`Tests run: N, Failures: 0, Errors: 0, Skipped: 0` or `Test Files N passed, Tests N passed`);
- the CI run id for CI results;
- for each new test, the red CI run id (it failed for the intended reason, quoted) and the green run id, as in P7.3.

The record states what was not run and why. A claim without a run behind it is written as "not verified".

## 10. Release gates

A release candidate is a commit on `main`. Every gate needs a runnable command.

| Gate | Condition | Command |
|---|---|---|
| G1 | Backend tests: 0 failures, 0 errors, 0 skipped | `cd BE && mvn --batch-mode --no-transfer-progress test` |
| G2 | Frontend tests: 0 failed | `cd FE && npm test` |
| G3 | Frontend production build succeeds | `cd FE && npm run build` |
| G4 | Contract: endpoints and security requirements match | `cd BE && mvn --batch-mode -Dtest=OpenApiContractTest test` (and N4 once it exists) |
| G5 | All P0 tests pass (the named tests of K1 to K8 in section 4 plus N1 to N7) | the G1 command; the P0 list is kept in the evidence file so a skipped or deleted test is visible |
| G6 | MySQL persistence subset passes (after N8) | the N8 command, run by the CI MySQL job |
| G7 | E2E main journey passes (after N9) | the N9 command, run by the CI E2E job |
| G8 | CI is green on the release commit | `gh run list --branch main --limit 1 --json conclusion,headSha` |
| G9 | No real AI call from tests | N7 passes (inside G1) |

Until N8 and N9 are implemented, G6 and G7 are reported as "not yet available", not as passed.

## 11. Explicitly not tested, and why

- Writing, Speaking, adaptive learning, group classes, payments: outside the approved MVP.
- The exact text of AI explanations: it is not deterministic and not a requirement; only status and failure handling are tested.
- The real Anthropic API and the real word-lookup services: external, slow, unstable, and a cost; the stub covers the contract.
- Load and latency: there is no performance requirement. Query counts are already pinned by `PartStatsQueryCountTest` and `StreakQueryCountTest`; the 5-second grading limit is covered through the submit time budget (R2), not measured.
- The question generator and audio tool (`tools/question-generator`): a separate Python tool with its own validation, not part of the app runtime.
- Pixel-level visual regression and cross-browser (Playwright runs Chromium only), real mobile devices, and screen readers: no automated tool is planned; P7.4 evidence was manual.
- Deployment checks (Railway, Vercel, Dockerfile) and secret rotation: operational, not test-suite scope.
- Vocabulary, flashcards, streak and mistakes beyond their existing tests (K16).
- The exact second of the time-limit boundary (needs a clock injection; see section 5).
- Code coverage percentage: deliberately not a goal.

## 12. Decisions (approved 2026-12-05)

1. The risk ranking, including the impact and likelihood numbers, and the P0 rule in section 3.
2. The layer choices in section 4 and the nine new tests in section 5.
3. A change to `.github/workflows/engcoach-ci.yml` to add a MySQL service job (N8) and an E2E job (N9). This is a new tool (Playwright) and a new folder; the proposed location is `taskflow-app/e2e/`.
4. The release gates in section 10, including that G6 and G7 stay "not yet available" until N8 and N9 exist.
5. The "not tested" list in section 11.

## 13. Validation checklist

- [x] Every feature in the specification, and every risk of impact 4 or 5, maps to at least one layer (sections 3 and 4).
- [x] Each release gate has a command; the unverified ones are marked.
- [x] AI-dependent behavior is tested through a stub with failure handling (section 7, N6, N7).
- [x] Nothing outside the approved scope is planned (section 11).
- [x] Owner approval (section 12), 2026-12-05.
