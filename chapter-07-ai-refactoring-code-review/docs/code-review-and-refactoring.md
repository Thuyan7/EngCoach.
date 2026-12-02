# EngCoach - Code Review and Refactoring Record

Step: P7.1 (Review the codebase). Review gate, inspect-and-report mode.

Status of this document: findings reviewed and decided by the project owner. Decisions are recorded in the table below. No code was changed during P7.1. Only findings marked `accepted` may be refactored in P7.3.

Evidence paths are relative to `chapter-06-ai-coding-pair-programming/taskflow-app/`.
`BE` = `backend/engcoach-backend/src/main/`, `(java)` = `java/com/engcoach/`, `FE` = `frontend/src/`.

Verification method: all evidence comes from static code reading. Nothing was reproduced at runtime (Maven cannot run offline in the review environment; the backend is verified through CI only). Items that were not reproduced are labelled "suspected".

Severity: high / medium / low. Category: defect / risk / limitation / preference.

## Decisions

Decision date: 2026-11-28. The owner accepted all 21 findings. Notes on what "accepted" means for the findings whose smallest fix is documentation or acknowledgement only are given in the last column.

| ID | Severity | Category | Title | Decision | Note for P7.3 |
|----|----------|----------|-------|----------|---------------|
| D1 | high | defect | Unsupported attempt type causes a 500 that is not RFC 9457 | accepted, closed in P7.3 | Fixed; see closure note under D1 |
| R1 | high | risk | No CORS configuration in the backend | accepted, closed in P7.3 | Fixed; see closure note under R1 |
| R2 | high | risk | Submit calls the AI sequentially with no timeout | accepted, closed in P7.3 | Fixed; see closure note under R2 |
| R3 | medium | risk | Unsafe production defaults | accepted, closed in P7.3 | Fixed; see closure note under R3 |
| R4 | medium | risk | No generic or DataIntegrityViolation handler | accepted, closed in P7.3 | Fixed; see closure note under R4 |
| R5 | medium | risk | Register race on duplicate email | accepted, closed in P7.3 | Fixed; see closure note under R5 |
| R6 | medium | risk | Answer save race, no unique (attempt_id, question_id) | accepted, closed in P7.3 | Fixed; see closure note under R6 |
| R7 | medium | risk | No indexes or foreign keys on core tables | accepted, closed in P7.3 (foreign keys deferred) | Index added; see closure note under R7 |
| R8 | medium | risk | MOCK_TEST uses the whole question bank (suspected spec mismatch) | accepted, closed in P7.3 | Fixed: MOCK_TEST runs on the published Test with the smallest id |
| R9 | medium | risk | N+1 in streak calculation | accepted, closed in P7.3 | Fixed; see closure note under R9 |
| R10 | low | risk | Concurrent submits can grade twice | accepted, closed in P7.3 | Fixed; see closure note under R10 |
| R11 | low | risk | Client-side countdown, auto-submit does not retry (suspected) | accepted, closed in P7.3 | Fixed: automatic submit at time zero retries 5 times |
| D2 | low | defect | Missing Test returns an "attempt not found" problem | accepted, closed in P7.3 | Fixed; see closure note under D2 |
| D3 | low | defect | ResultPage uses POST submit to read a result | accepted, closed in P7.3 | Fixed; see closure note under D3 |
| L1 | medium | limitation | Password reset token written to the log | accepted, closed in P7.3 | Fixed: token logged only when the dev profile enables it |
| L2 | medium | limitation | openapi.yaml does not match the code | accepted, closed in P7.3 | Fixed: openapi.yaml updated to match the code, guarded by a contract test |
| L3 | low | limitation | JWT in localStorage, no refresh token | accepted, closed in P7.3 | Documented in the README; no code change |
| L4 | low | limitation | Login timing differs for unknown email | accepted, closed in P7.3 | Fixed: unknown email now compares against a dummy BCrypt hash |
| Q1 | low | limitation | Leitner box / nextReviewAt may count as adaptive learning | accepted, closed in P7.3 | Owner decision: keep; documented in the README |
| P1 | low | preference | String-typed attempt type and status | accepted, closed in P7.3 | Done: AttemptType and AttemptStatus enums |
| P2 | low | preference | Mock data code no longer used by the frontend (suspected) | accepted, closed in P7.3 | Removed the two unused files |

## Findings

All findings were proposed with status `proposed` and then decided as shown above.

### Defects

#### D1 - Unsupported attempt type causes a 500
- Severity: high. Category: defect.
- Evidence: `(java)attempts/AttemptsService.java:144-145` throws `IllegalArgumentException("Unsupported attempt type.")`. `(java)common/GlobalExceptionHandler.java` has handlers only for project exceptions and `MethodArgumentNotValidException` (lines 33-165). It has no handler for `IllegalArgumentException` or `Exception`. `application.yml` has no `spring.mvc.problemdetails` setting.
- Suspected (not reproduced): the response is a 500 with Spring's default body instead of `application/problem+json`. Repro: `POST /attempts` with body `{"type":"FOO"}` and a valid token.
- Related: architecture rule "RFC 9457 everywhere"; openapi `type` enum.
- Smallest fix: replace the exception with a domain exception that has a 422 handler, or validate `type` in `StartAttemptRequest`.
- Closure (P7.3, 2026-11-28): Closed. Reproduced in CI: the new regression test failed on the old code with `ServletException ... IllegalArgumentException: Unsupported attempt type.` (commit f24fce0, backend `Tests run: 51, Errors: 1`). Fix: `UnsupportedAttemptTypeException` plus a 422 handler (`https://engcoach.app/problems/unsupported-attempt-type`) in `GlobalExceptionHandler`; `AttemptsService` throws the new exception. Supported attempt types are unchanged. After the fix CI reported `Tests run: 126, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success (PR #20). Regression test: `AttemptsControllerTest.startAttempt_withUnsupportedType_returns422Problem`. `openapi.yaml` unchanged (422 problem already declared for `POST /attempts`; the `type` enum drift is tracked in L2). Verification was done through CI because Maven cannot run offline in this environment.

#### D2 - Missing Test returns the wrong problem
- Severity: low. Category: defect.
- Evidence: `(java)tests/TestCatalogService.java:27-28` throws `AttemptNotFoundException` when a Test is missing or unpublished, so the problem type and title talk about an attempt.
- Smallest fix: add `TestNotFoundException` with a 404 handler.
- Closure (P7.3, 2026-11-29): Closed. CI before the fix (PR #30): `Tests run: 154, Failures: 2`; `GET /tests/999999` and starting an attempt on an unknown Test both returned `.../attempt-not-found` where `.../test-not-found` was expected; the unknown-attempt test passed as an invariant. The first CI run of that commit failed only because Maven Central returned HTTP 429 (infrastructure); the job was re-run and gave the red result above. Fix: new `TestNotFoundException` with a 404 handler (`.../test-not-found`, title "Test not found") in `GlobalExceptionHandler`, used in `TestCatalogService.getTest` and, as a deliberate extension of the finding (same root cause, not cited in its evidence), in `AttemptsService.startSelectedTest`. Status stays 404; an unknown attempt id still returns `attempt-not-found`. Intended behavior change: only the problem `type` and `title` for a missing or unpublished Test. After the fix CI reported `Tests run: 154, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `tests/TestNotFoundProblemTest` (3). The frontend was checked only by search, not screen by screen, for use of this problem type. `openapi.yaml` unchanged (404 already exists; the detailed problem types belong to L2). Verification was done through CI because Maven cannot run offline in this environment.


#### D3 - ResultPage uses POST to read a result
- Severity: low. Category: defect.
- Evidence: `FE pages/ResultPage.jsx:42` calls `submitAttempt` (POST) when `location.state.result` is absent (page refresh, opened from history). The server is idempotent (`AttemptGradingService.java:72-74`), so the result is correct, but a write operation is used to read.
- Smallest fix: build the result from `getAttempt` data or a GET result endpoint. No visible behaviour change.
- Closure (P7.3, 2026-11-29): Closed. Correction to the proposed fix: `GET /attempts/{id}` has no score, `isCorrect` or explanations, so the result could not be built from it; the finding's other option was used, a read-only result endpoint. `openapi.yaml` already named `GET /attempts/{id}/result` as a placeholder for exactly this need, so that endpoint was implemented. The page already checked `status === "SUBMITTED"` before reading, so "never grades an unsubmitted attempt" was already true. Before the fix: backend CI (PR #31) `Tests run: 158, Failures: 4` (the four new endpoint tests got 404, no route); frontend run locally `2 failed, 14 passed` in `ResultPage.test.jsx`, and frontend CI was red. Fix: `GET /attempts/{id}/result` (`AttemptsService.getResult`) returns the stored result in the same shape as the submit response; it never grades and never calls the AI; 404 unknown, 403 another user's attempt, 409 `.../attempt-not-submitted` (new `AttemptNotSubmittedException`) when not submitted. `ResultPage` reads it with `getAttemptResult` instead of `POST /submit` when opened without navigation state; arriving from the test screen still uses the submit response passed in navigation state. `openapi.yaml` and one line of `BACKEND_AUDIT.md` updated together with the code. Two existing `ResultPage.test.jsx` tests that asserted the old POST-on-revisit behavior were changed to the new endpoint, with an added assertion that submit is never called; their rendering assertions were kept and no test was deleted. After the fix: backend CI `Tests run: 158, Failures: 0, Errors: 0`, BUILD SUCCESS; frontend run locally `20 files, 190 tests passed`; frontend CI success. Regression tests: `attempts/AttemptResultEndpointTest` (4). Not checked in a real browser. Backend verification was done through CI because Maven cannot run offline in this environment.


### Risks

#### R1 - No CORS configuration
- Severity: high. Category: risk.
- Evidence: `BE config/SecurityConfig.java` has no CORS configuration. The frontend relies on the Vite dev proxy (`FE ../vite.config.js`).
- Impact: with the frontend and backend on different origins (for example Vercel and Railway) browsers block every request that carries `Authorization`. Local runs and CI stay green, so this is not caught.
- Related: ADR-001 (deployment), implementation plan.
- Smallest fix: a `CorsConfigurationSource` with allowed origins from an environment variable, or an explicit same-origin proxy decision for deployment.
- Closure (P7.3, 2026-11-28): Closed. CI before the fix (PR #22): `Tests run: 136, Failures: 2`; the two tests for the allowed origin failed (preflight without a token was not answered with CORS headers), while the rejected-origin test and the default-off test passed. Fix: `SecurityConfig` has a `corsConfigurationSource` bean driven by `engcoach.cors.allowed-origins` (env `CORS_ALLOWED_ORIGINS`, comma separated, default empty) and enables `.cors(...)` in the security chain, so preflights are answered before JWT authentication. Allowed methods GET, POST, PUT, PATCH, DELETE, OPTIONS; headers Authorization and Content-Type; credentials off (Bearer header, no cookies). With the property empty no origin is allowed, as before. After the fix CI reported `Tests run: 136, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `config/CorsConfigTest` (3) and `config/CorsDisabledByDefaultTest` (1). Deployment note: set `CORS_ALLOWED_ORIGINS` on Railway to the frontend origin. Not verified with a real browser or deployment, only with MockMvc. The comment "Known gap: CORS" in `frontend/vite.config.js` is now outdated and was left unchanged (out of scope). `openapi.yaml` unchanged. Verification was done through CI because Maven cannot run offline in this environment.


#### R2 - Submit calls the AI sequentially with no timeout
- Severity: high. Category: risk.
- Evidence: `(java)attempts/AttemptsService.java:389-393` calls `generateAndSaveExplanation` for each wrong answer, one after another, inside the submit request. `(java)ai/AnthropicExplanationService.java:47-49` builds the `RestClient` without connect or read timeouts.
- Impact: submit time grows with the number of wrong answers, and one hanging call hangs the request.
- Related: approved decisions #2 and #7 (explanation outside the transaction, `UNAVAILABLE` on failure); feature spec "auto-score + explanation".
- Smallest fix: set timeouts on the `RestClient` and a total time budget; on expiry mark the explanation `UNAVAILABLE` so the existing retry endpoint handles it. No asynchronous rewrite.
- Closure (P7.3, 2026-11-28): Closed. CI before the fix (PR #23): `Tests run: 138, Failures: 2`; both new tests failed because the AI endpoint was not configurable (the fake server received 0 calls), so this red proves the missing seam, not the hang itself; the missing timeout was confirmed by reading `AnthropicExplanationService.java:47-49`. Fix: the `RestClient` now has connect and read timeouts (`engcoach.anthropic.timeout`, env `ANTHROPIC_TIMEOUT`, default 10 s), and `submitAttempt` stops calling the AI once `engcoach.anthropic.submit-budget` (env `ANTHROPIC_SUBMIT_BUDGET`, default 20 s) is spent; the remaining wrong answers are saved as `UNAVAILABLE` and can be filled in with the existing retry endpoint. Worst case for one submit is about 30 s (20 s budget plus one last call of up to 10 s); the two defaults are the implementer's choice and can be changed. Added `engcoach.anthropic.base-url` (default the real API) so tests can use a local fake server. Grading, scoring, response shape and the retry endpoint are unchanged. After the fix CI reported `Tests run: 138, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `attempts/ExplanationTimeoutTest` (2). `openapi.yaml` unchanged. Verification was done through CI because Maven cannot run offline in this environment; not tested against the real Anthropic API.


#### R3 - Unsafe production defaults
- Severity: medium. Category: risk.
- Evidence: `BE resources/application.yml:7` default DB password `1234`; `:22` default JWT secret (the comment says not to deploy with it, but nothing fails at startup); `:33`, `:35`, `:37` seed, import and refresh flags default to `true` while the comment at `:32` says "Leave false for normal/production deployments".
- Impact: a missing environment variable still starts production with a public secret, loads sample data, and overwrites generated Tests in place.
- Smallest fix: default the seed flags to `false` (enable them in a dev profile) and fail fast when the secret is the default value in a production profile.
- Closure (P7.3, 2026-11-29): Closed. CI before the fix (PR #24): `Tests run: 142, Failures: 4`; all four new tests failed on real behavior (the three question-bank flags defaulted to `true`, `JWT_SECRET` and `DB_PASSWORD` had built-in defaults, and `application-dev.yml` did not exist). Fix: in `application.yml`, `DB_PASSWORD` and `JWT_SECRET` have no default (a missing value stops the application at startup with "Could not resolve placeholder") and the three flags (`ENGCOACH_SEED_SAMPLE_QUESTIONS`, `ENGCOACH_IMPORT_GENERATED_TESTS`, `ENGCOACH_REFRESH_GENERATED_TESTS`) default to `false`; the new `application-dev.yml` restores the old local values (password `1234`, a dev-only JWT secret, flags `true`) for the `dev` profile. Intended behavior change: local runs must use the `dev` profile (`mvn spring-boot:run "-Dspring-boot.run.profiles=dev"`); a deployment must set `DB_PASSWORD` and `JWT_SECRET` and must not use `dev`. README run instructions and variable table updated. After the fix CI reported `Tests run: 142, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `config/ProductionDefaultsTest` (4), which read the real `src/main` files because `src/test/resources/application.yml` shadows them in other tests. `openapi.yaml` unchanged. Not verified by starting the application against a real MySQL; verification was done through CI because Maven cannot run offline in this environment.


#### R4 - No generic or DataIntegrityViolation handler
- Severity: medium. Category: risk.
- Evidence: `(java)common/GlobalExceptionHandler.java` has no handler for `Exception`, `DataIntegrityViolationException` or `HttpMessageNotReadableException`. Suspected: malformed JSON and database errors return Spring's default body, not problem+json.
- Related: "RFC 9457 everywhere, no ad-hoc shapes".
- Smallest fix: add these handlers returning `ProblemDetail`; the generic 500 must not leak internals.
- Closure (P7.3, 2026-11-28): Closed. CI before the fix (PR #21): `Tests run: 132, Failures: 1, Errors: 2`; exactly the three new tests failed (malformed JSON, constraint violation, unexpected exception), the three behavior-preservation tests passed. Fix: `GlobalExceptionHandler` now extends `ResponseEntityExceptionHandler`; the 422 validation handler became an override with the same body; added 400 `.../malformed-request`, 409 `.../data-conflict` (database message never returned) and a generic 500 `.../internal-error` (details only in the log); Spring Security exceptions are re-thrown so 401/403 still come from the security filters. Intended behavior change: Spring MVC's own errors (405, 415, type mismatch) now also have problem+json bodies, with unchanged statuses. After the fix CI reported `Tests run: 132, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `common/ErrorHandlingTest` (6 tests). `openapi.yaml` unchanged; whether the new 400/409/500 responses should be declared is tracked in L2. Verification was done through CI because Maven cannot run offline in this environment.


#### R5 - Register race
- Severity: medium. Category: risk.
- Evidence: `(java)auth/AuthService.java:60-67` checks `existsByEmailIgnoreCase` and then saves. The `email` column is unique (`User.java:28`), so no duplicate is created, but the losing concurrent request gets `DataIntegrityViolationException` (see R4) and a 500 instead of the documented "email already registered" failure.
- Smallest fix: catch `DataIntegrityViolationException` around `save` and throw `EmailAlreadyRegisteredException`.
- Closure (P7.3, 2026-11-29): Closed. Correction to the finding: after R4 was fixed, the losing request already received 409 `data-conflict` instead of a 500, so the remaining defect was the wrong problem type. CI before the fix (PR #25): `Tests run: 144, Failures: 1`; `$.type` was `.../data-conflict` where `.../email-already-registered` was expected; the ordinary-duplicate test passed. Fix: `AuthService.register` catches `DataIntegrityViolationException` around `save` and throws `EmailAlreadyRegisteredException`, the same failure as the ordinary duplicate check (409 `email-already-registered`). No second user is created. After the fix CI reported `Tests run: 144, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `auth/AuthRegistrationRaceTest` (2). The race is simulated deterministically (the existence check is stubbed to report "not registered"); it was not reproduced with two truly concurrent requests. `openapi.yaml` unchanged (409 for a duplicate email already exists). Verification was done through CI because Maven cannot run offline in this environment.


#### R6 - Answer save race
- Severity: medium. Category: risk.
- Evidence: `(java)attempts/AttemptsService.java:247-255` reads and then upserts by (attempt, question). `Answer.java` declares no unique constraint (a search for `unique`, `@Index` and `@Version` across `main` finds only `VocabWord`, `PasswordResetToken` and `User`). The frontend serialises saves per question (`FE pages/TestPage.jsx:200`, `chains`), so this needs two tabs or devices on the same attempt.
- Suspected (not reproduced): duplicate rows, after which `findByAttemptIdAndQuestionId` fails with more than one result.
- Smallest fix: unique constraint on `(attempt_id, question_id)` and handle the violation by updating the existing row.
- Closure (P7.3, 2026-11-29): Closed. CI before the fix (PR #26): `Tests run: 146, Failures: 2`; the database accepted a second answer for the same (attempt, question), and after a simulated race there were 2 rows instead of 1. Fix: unique constraint `uk_answers_attempt_question` on `answers(attempt_id, question_id)`; `saveAnswer` is no longer one `@Transactional` method (each repository call is its own short transaction), so a save that loses the race and hits the constraint is caught and turned into an update of the existing row. Intended behavior change: the losing save now succeeds by updating the winner's row. `saveAnswer` is the only place that creates an `Answer`. After the fix CI reported `Tests run: 146, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `attempts/AnswerUniquenessTest` (2). `openapi.yaml` unchanged. Deployment note: the project uses `ddl-auto: update`; an existing database that already has duplicate rows will not get the constraint (Hibernate logs a warning and starts). Check with `SELECT attempt_id, question_id, COUNT(*) FROM answers GROUP BY attempt_id, question_id HAVING COUNT(*) > 1;` and remove duplicates first. The race was simulated with a stub, not reproduced with two truly concurrent requests. Verification was done through CI because Maven cannot run offline in this environment.


#### R7 - No indexes or foreign keys on core tables
- Severity: medium. Category: risk.
- Evidence: `Attempt.java` and `Answer.java` use plain `Long` ids with no `@Index` and no JPA relations, while `chapter-05.../design/data-model.mmd` draws foreign keys. Frequent queries: `findByUserId`, `findByAttemptId`.
- Impact: full table scans as data grows; no referential integrity in the database. `ddl-auto: update` (approved for the MVP) does not add them.
- Smallest fix: `@Table(indexes = ...)` for `attempts(user_id)` and `answers(attempt_id)`. Foreign keys are optional and only if they stay minimal.
- Closure (P7.3, 2026-11-29): Closed for the indexes; foreign keys are deferred (optional in the finding, and they could complicate delete and seed ordering). CI before the fix (PR #27): `Tests run: 148, Failures: 1`; the schema had only the primary key on `attempts` (`found [[id]]`). Fix: `idx_attempts_user_status` on `attempts(user_id, status)`; every `AttemptRepository` query starts with `user_id` and history and resume also filter by `status`, so one composite index serves them (a deliberate widening of the proposed `attempts(user_id)`). No extra index on `answers`: all `AnswerRepository` queries start with `attempt_id`, and the unique `(attempt_id, question_id)` index added for R6 already serves them; a separate index would be redundant. Behavior is unchanged. After the fix CI reported `Tests run: 148, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `attempts/AttemptIndexesTest` (2; the `answers` test passed before and after, as an invariant). No performance measurement was made. With `ddl-auto: update` an existing MySQL database gets the new index at the next startup. `openapi.yaml` unchanged. Verification was done through CI because Maven cannot run offline in this environment.


#### R8 - MOCK_TEST uses the whole question bank
- Severity: medium. Category: risk (suspected spec mismatch).
- Evidence: `(java)attempts/AttemptsService.java:346-348` and `AttemptGradingService.java:159` (`findAll`) use every question for MOCK_TEST; the total is the size of the whole bank (`AttemptGradingService.java:95`).
- Impact: once many Tests are imported, a "mock test" exceeds the 200-question TOEIC structure. The exact size in the feature spec was not confirmed, so this is suspected.
- Smallest fix: confirm the intended scope, then restrict MOCK_TEST to a fixed Test if needed.
- Closure (P7.3, 2026-11-30): owner decided MOCK_TEST runs on one fixed Test, chosen by the server as the published Test with the smallest id. The attempt stores `testId`; its questions, `totalQuestions` and accepted answers come from that Test. With no published Test (or an empty one) the start returns 422. Attempts started before the change have no `testId` and keep the whole-bank behavior. Regression tests: `MockTestScopeTest` (5 red on the old code, 166 backend tests green after the fix); existing MOCK_TEST tests only gained a fixture that publishes a Test. `openapi.yaml` updated. Limit: the size is whatever the Test holds, 200 questions is not enforced.

#### R9 - N+1 in streak calculation
- Severity: medium. Category: risk.
- Evidence: `(java)streak/StreakService.java:42-43` calls `findByAttemptId` once per attempt.
- Smallest fix: one query such as `findByAttemptIdIn(ids)`, or a query by `userId`.
- Closure (P7.3, 2026-11-29): Closed. CI before the fix (PR #28): `Tests run: 150, Failures: 1`; `GET /streak` ran 2 SQL statements with 1 attempt and 7 with 6 attempts (one extra query per attempt). Fix: `AnswerRepository.findByAttemptIdIn` loads the answers of all the user's attempts in one query, and `StreakService.streakOf` uses it (and skips it when the user has no attempts), so the request runs a fixed two queries. The streak result is unchanged (days with an answer, current and longest streak, `studiedToday`, days of the month; answers without `answeredAt` still fall back to the attempt start). After the fix CI reported `Tests run: 150, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression tests: `streak/StreakQueryCountTest` (2, counting statements through Hibernate statistics); the existing `StreakApiTest` was not changed. `openapi.yaml` unchanged. Out of scope, not fixed: `AttemptStatsService.java:86` calls `findByAttemptId` inside a loop over attempts and may have the same N+1 pattern (not measured); it could become a new finding. Not measured on large data. Verification was done through CI because Maven cannot run offline in this environment.


#### R10 - Concurrent submits
- Severity: low. Category: risk.
- Evidence: `(java)attempts/AttemptGradingService.java:65-101` has no locking and no `@Version`. Two concurrent requests can both see `IN_PROGRESS`, both grade, and `submitAttempt` (`AttemptsService.java:388-393`) then calls the AI twice. The frontend has `submissionLock` (`FE pages/TestPage.jsx:205,266`), so one tab is unlikely to trigger it.
- Smallest fix: `@Version` on `Attempt` or a pessimistic lock on the status change.
- Closure (P7.3, 2026-11-29): Closed. CI before the fix (PR #29): `Tests run: 151, Failures: 1`; with two simultaneous submits both reported `justGraded = true` (`expected: <1> but was: <2>`). The first CI run of that commit failed only because Maven Central returned HTTP 429 (infrastructure, not a test result); the job was re-run and gave the red result above. Fix: `AttemptRepository.findByIdForUpdate` (`PESSIMISTIC_WRITE`) is used by `AttemptGradingService.gradeAndPersist`, so a second simultaneous submit waits for the first grading to commit, then sees the attempt already `SUBMITTED` (`justGraded = false`) and skips grading and AI explanations. A row lock was chosen over `@Version` because `@Version` needs a new column on `attempts`, and existing MySQL rows would hold `NULL` under `ddl-auto: update`. Intended behavior change: the second submit waits briefly, then returns the stored result. After the fix CI reported `Tests run: 151, Failures: 0, Errors: 0`, BUILD SUCCESS, frontend success. Regression test: `attempts/ConcurrentSubmitTest` (1, two real threads, overlap forced with a 500 ms barrier). Limits: run on H2, not on MySQL (`SELECT ... FOR UPDATE` is standard InnoDB behavior but was not run there); the barrier timing could in theory be slow on a very loaded CI. `openapi.yaml` unchanged. Verification was done through CI because Maven cannot run offline in this environment.


#### R11 - Client-side countdown (suspected)
- Severity: low. Category: risk.
- Evidence: `FE pages/TestPage.jsx:289-312` decrements locally every second from a server value read once; at zero it calls `submit(true)` once (`autoSubmitTriggered`, lines 301-303). If the network fails at that moment, `submit` sets an error state (lines 280-284) while `autoSubmitTriggered` stays `true`, so there is no automatic retry; only the manual submit remains. The server stays the source of truth for time (`AttemptTimeExpiredException`).
- Smallest fix: allow automatic retry or show a clear "Submit again" action. Reproduce with a simulated network failure first.
- Closure (P7.3, 2026-11-30): reproduced first with a simulated network failure: after a failed automatic submit only 1 `POST /submit` was sent in 3 seconds; the error message and the manual button worked but nothing retried. The owner chose a bounded automatic retry: `TestPage.jsx` now retries the automatic submit at time zero every 5 seconds, at most 5 times, then stops and keeps the error message and the manual button. Manual submits are not retried. Regression tests: `TestPageAutoSubmitRetry.test.jsx` (2 red on CI before the fix, 194 frontend tests green after). No API change. Limits: tested with fake timers and a mocked `fetch`, not in a real browser; no countdown to the next retry is shown.
- New observation, fixed afterwards (2026-12-01, PR #42): the "Submit anyway" button uses `onClick={submit}`, so the click event is passed as `force` (always truthy) and that submit skips the "answers not saved yet" check. Left for the owner to decide. Fixed with `onClick={() => submit()}`: the button no longer skips the unsaved-answers check. Reproduced first (an answer whose save failed plus unanswered questions still sent the submit request); `TestPageSubmitAnyway.test.jsx` was red on CI before the fix and 197 frontend tests pass after. The automatic submit at time zero still passes `force` on purpose. Limit: fake `fetch` and timers, not a real browser.

### Limitations

#### L1 - Password reset token in the log
- Severity: medium. Category: limitation.
- Evidence: `(java)auth/AuthService.java:122-125` logs the raw token at INFO. The code marks it "DEV-ONLY STAND-IN"; no email provider is approved (`SLICE-S4-NOTES.md`).
- Smallest fix: log only in the dev profile. Real email delivery remains out of scope.
- Closure (P7.3, 2026-11-30): `AuthService` now logs the raw reset token only when `engcoach.auth.log-reset-token` is true; the default is false and `application-dev.yml` sets it to true, so only the dev profile logs it. The token is still created and stored as a hash and the response is unchanged. Regression tests: `ResetTokenLogTest` (2 red on CI before the fix, 169 backend tests green after). `AuthPasswordResetTest` only gained the property in its `@SpringBootTest` annotation because it reads the token from the log. README updated. Consequence: outside the dev profile password reset cannot be completed until real email delivery exists (out of scope). Limit: not run with a real dev profile start; the log user id is unchanged.

#### L2 - openapi.yaml does not match the code
- Severity: medium. Category: limitation.
- Evidence: `chapter-05.../design/openapi.yaml:116` lists `type: [PART_PRACTICE, MOCK_TEST]`, while the code also supports `TEST` and `MISTAKE_PRACTICE` (`AttemptsService.java:141-146,233-242`). Vocabulary, flashcard, statistics and streak endpoints were not compared one by one (suspected missing from the contract).
- Source precedence: the owner's newer decisions (Tests, mistake practice, flashcards) outrank openapi, so the document should be updated, not the code.
- Smallest fix: update openapi.yaml to match the code.
- Closure (P7.3, 2026-11-30): `openapi.yaml` now lists the 27 endpoints the backend serves (14 were missing: tests, streak, vocabulary and flashcards, mistakes, part statistics, attempt score), the four attempt types (`PART_PRACTICE`, `MOCK_TEST`, `TEST`, `MISTAKE_PRACTICE`) with `testId` and `parts`, the `testId`, `selectedParts` and question-group fields, and the 404/409/422 problems the code returns. `servers` changed from `/api` to `/` because the backend has no `/api` prefix. Guard: `OpenApiContractTest` compares the spec with Spring's handler mappings in both directions and checks the attempt type enum (2 red on CI before the update, 172 backend tests green after). Limit: the test does not check individual fields or error codes; those were compared by hand with the controllers, DTOs and `GlobalExceptionHandler`, and the YAML was checked for validity and `$ref`s only. The vocabulary `review` description should be revisited if Q1 removes the Leitner scheduling.

#### L3 - JWT in localStorage, no refresh token
- Severity: low. Category: limitation.
- Evidence: `FE auth/AuthContext.jsx:27`; TTL 3 hours, no refresh (`BE auth/JwtService.java`). Exposed if an XSS bug exists; the user is signed out mid-test after expiry (answers are saved continuously, so no data is lost).
- Smallest fix: document the limitation; no code change.
- Closure (P7.3, 2026-11-30): documentation only. The README has a new section "Known limitation: sign-in session": 3-hour access token without a refresh token, the token kept in `localStorage` (exposed if an XSS bug is ever added; the frontend has no `dangerouslySetInnerHTML`), and the sign-out on expiry. Correction to the finding: answers already saved are kept, but an answer being saved at the exact moment of expiry is lost (the frontend signs out on 401 while saving), and a 2-hour mock test started late in a session can be cut by the sign-out. No code change and no test; the facts were checked against `JwtService`, `AuthContext.jsx` and `TestPage.jsx`. CI does not run for README-only changes (path filter). Not done: a refresh token or an HttpOnly cookie, which needs a decision on session length and storage.

#### L4 - Login timing difference
- Severity: low. Category: limitation.
- Evidence: `(java)auth/AuthService.java:82-83` returns immediately when the email is unknown and skips the password hash comparison. The message is the same but the timing differs (suspected, not measured). `forgotPassword` responds identically (`:100-108`).
- Smallest fix: compare against a dummy hash when the user is not found.
- Closure (P7.3, 2026-11-29): `AuthService.login` now runs `passwordEncoder.matches` against a precomputed dummy hash when the email is unknown, then throws the same `InvalidCredentialsException`. Regression tests: `LoginTimingTest` (red on the old code with "Wanted but not invoked", green after the fix; 160 backend tests pass) and an invariant test that unknown email and wrong password return the same 401 problem. Limit: the test checks the mechanism (same hash work), not wall-clock time, which was not measured before or after. No API change, so `openapi.yaml` is unchanged.

#### Q1 - Leitner box / nextReviewAt and "adaptive learning"
- Severity: low. Category: limitation (owner decision).
- Evidence: `(java)vocab/VocabWord.java` has `box` and `nextReviewAt` (Leitner schedule). The PRD excludes adaptive learning. Vocabulary and flashcards were added later by the owner's decision, but automatic scheduling could be read as adaptive. No conclusion is drawn here.
- Smallest fix: none if the owner confirms the scheduling stays. The owner decides in P7.3 whether to keep or remove it.
- Closure (P7.3, 2026-11-30): owner decision, keep the Leitner `box` / `nextReviewAt` scheduling. No code change. Facts checked first: `ReviewSchedule` only orders a flashcard deck (words that waited longest since their review come first); it hides no card, every word can be studied at any time, a deck holds 20 cards by default and at most 50, and the frontend never shows `box` or `nextReviewAt`. The README section "About the flashcard order" records it as a deliberate, limited exception to the requirements, which list adaptive learning as out of scope. Not checked: whether the UI lets the learner choose the deck size. CI does not run for README-only changes.

### Preferences (never blocking)

#### P1 - String-typed attempt type and status
- Severity: low. Category: preference.
- Evidence: `AttemptsService.java:141-144,233-242` compares strings such as `"MOCK_TEST"` and `"PART_PRACTICE"`; `status` is also a string (`Attempt.STATUS_SUBMITTED`). Enums are suggested.
- Closure (P7.3, 2026-12-01): refactor with no visible change. `AttemptType` (4 values, `parse` returns null for a name that is not exact) and `AttemptStatus` (2 values) replace the strings in `Attempt`, `AttemptRepository`, `AttemptsService`, `AttemptGradingService`, `AttemptStatsService`, `MistakeService` and the DTOs (which still send the same names). The entity keeps plain varchar columns (`@Enumerated(STRING)` with `@JdbcTypeCode(VARCHAR)`), so stored values do not change. Evidence: the first test commit failed to compile (`AttemptType` missing), then 176 backend tests passed; `AttemptEnumsTest` pins plain varchar columns, the same stored values and JSON names, and 422 for a type that is not exactly one of the four names. Three existing tests only changed the type of their arguments (`StreakQueryCountTest`, `ConcurrentSubmitTest`, `AttemptResultEndpointTest`). Limits: no real MySQL check (existing rows with a value outside the 4 types and 2 statuses would fail to load; the code only writes those values) and the varchar column was checked on H2 only. `Answer.EXPLANATION_STATUS_*` stay strings. No API change.

#### P2 - Unused mock data code (suspected)
- Severity: low. Category: preference.
- Evidence: `FE api/questions.js:1` imports `mock/mockQuestions.js`. No other user of it was found; whether `api/questions.js` itself is still imported was not fully checked.
- Closure (P7.3, 2026-12-01): checked first that nothing uses the files. No file in `src`, no test, no dynamic import and no other document references `api/questions.js` or `mock/mockQuestions.js`, and `loadQuestions`, `QUESTIONS_ARE_SAMPLES` and `mockQuestionsFor` appear nowhere else (only `SLICE-S9-NOTES.md` mentions the files and says they were already removed, but they were still on `main`). Both files were deleted (57 lines); `src/mock` is gone. Evidence: 194 frontend tests and the build pass before and after, and the production bundle has the same name and size (`index-H9C_PJfy.js`, 252.27 kB), so the files were never in it. No fail-first test because this is dead code with no behavior change. Limit: only this repository was searched.
- Follow-up to R9 (2026-12-01, not one of the 21 findings): the possible N+1 noted at `AttemptStatsService.java:86` was confirmed and fixed. `GET /attempts/part-stats` ran a questions query and an answers query for every submitted attempt (CI before the fix: `statements with 1 attempt: 4, with 6 attempts: 19`). It now loads the answers of all attempts in one query and shares the question query between attempts with the same set of questions (same Part, or same Test and Parts); after the fix 178 backend tests pass, and `PartStatsQueryCountTest` also pins the statistics (3 attempts, 3 correct of 6, 50 percent). Limits: a mistake-practice attempt still costs one question query each; measured on H2 with Part practice attempts only. No API change.

## Excluded-feature check

No code supporting Writing or Speaking was found. The only mention is a comment confirming the exclusion at `(java)auth/User.java:17`. Adaptive learning: see Q1.

## Reviewed

- Register, login, forgot password: `AuthController`, `AuthService`, `JwtService`, DTOs.
- Security: `SecurityConfig`, `JwtAuthenticationFilter`, `RestAuthenticationEntryPoint`. Per-user isolation was checked: `AttemptGradingService.java:68-70` throws 403 for a non-owner, which matches the architecture.
- Test catalog, start attempt, save answer, remaining time, submit, grading, AI explanation, retry explanation, result, history, statistics, mistakes, streak, vocabulary.
- Error layer: `GlobalExceptionHandler` and the exceptions.
- Entities and repositories: `Attempt`, `Answer`, `User`, `VocabWord` and related repositories.
- Frontend: `api/*`, `AuthContext`, `App`, `TestPage`, `ResultPage`, `DashboardPage`, Vite config, CI workflow.
- Input documents: feature specification, architecture, ADR-003 and ADR-004, openapi.yaml, data-model.mmd, implementation plan, PRD scope.

Confirmed good points: correct answers are hidden until submit (`QuestionView`), submit is idempotent, remaining time is computed on the server, AI explanations run outside the grading transaction, and no excluded-feature code exists.

## Not reviewed

- No runtime reproduction and no performance or latency measurement.
- Test content was not read (125 backend `@Test` methods; quality and coverage not assessed).
- The openapi comparison covers only the `type` enum and the attempt endpoints; other endpoints, schemas and status codes were not compared.
- The password reset flow was not traced end to end; `HttpWordLookupSource` (MyMemory, dictionaryapi.dev) was only skimmed.
- `tools/question-generator`, question content quality and audio.
- UI depth: `theme.css`, accessibility, responsive behaviour, and the progress, mistakes, vocabulary and flashcard pages beyond functional behaviour.
- Deployment (Railway, Vercel, Dockerfile), real environment configuration, and secrets already exposed in history (the leaked Gemini key still needs rotation).
- The frontend is JavaScript, not TypeScript, so $typescript-pro does not apply.

## P7.2 - Runtime failure investigation

Status: not executed (no trigger).

P7.2 applies only to a reproducible runtime failure or an explicit evidence gap. On 2026-11-28 the owner reported no failure and supplied no reproduction steps, logs or observations. P7.1 produced only static, code-reading findings, and none of them was reproduced at runtime.

No diagnosis was therefore written and no cause was assumed from a symptom. The findings that are still "suspected" (D1, R4, R6, R8, R11, L4) keep that label. If a real failure is observed later (wrong score, 401/403 at the wrong time, timer or submit race, data not persisted, UI stuck), P7.2 will be run for it and the diagnosis will be added under the related finding after the owner approves it.

## Next step

P7.3 may refactor only the accepted findings. Suggested order: D1 and R4 (error shapes), R1, R2, R3, R5, R6, R7, R9, R10, then the low items. R8, R11 and Q1 need a confirmation or reproduction first.

## P7.4 - UI/UX alignment review

Step: P7.4 (Review UI/UX alignment with the approved design). Review gate, inspect-and-report mode. Date: 2026-12-01.

Status: decided by the project owner on 2026-12-01 (U1-U4 accepted for fixing, U5-U9 deferred, U10 kept as an accepted addition). Only accepted findings are fixed (small diffs, P7.3 workflow, before/after screenshots in `evidence/p7.4/`).

Evidence paths are relative to this `chapter-07-ai-refactoring-code-review/` folder. Raw measurements are in `evidence/p7.4/observations-*.json`.

### Method and limits

- Approved baseline: `product-design.md` (Concept C, Blue Trust, approved), `product-design-brief.md` (timer rule, states, accessibility), `feature-specification.md`, and the reviewed prototype `chapter-04-ai-for-product-design/prototype/index.html` (screenshot `00-prototype-dashboard.png`). No Figma file exists in the repository, so the prototype is the visual reference.
- The real frontend was run with `npm run dev` (Vite, http://localhost:5173) and driven with headless Chromium at 1280x800 and 375x800.
- Limit: the Spring backend cannot run in the review environment (Maven is offline). The API was answered at the network layer with responses in the shapes used by the frontend tests, so every state below is a frontend state. Not verified here: real data, real latency, the streak card (the mocked `/streak` returned 404, so the card is hidden by design), and Listening audio.
- Tools: design-auditor checks (palette, contrast, states, focus, motion, responsive) and web-design-guidelines checks (focus-visible, labels, touch targets, reduced motion) applied to `theme.css`, `styles.css` and the page components. The web-interface-guidelines rule file could not be fetched (URL not on the session allowlist), so those checks were applied from the skill's own rule summary, not from the live rule list.

### Findings

| ID | Severity | Release impact | Title | Decision |
|----|----------|----------------|-------|----------|
| U1 | high | blocks release | Timer never turns amber or red | accepted, closed in P7.4 |
| U2 | high | blocks release | Keyboard focus is invisible on several controls | accepted, closed in P7.4 |
| U3 | high | blocks release | Primary colour is green, not the approved Blue Trust | rejected, newer owner decision: keep the green palette |
| U4 | medium | blocks release | White text on primary buttons is 3.45:1 | accepted, closed in P7.4 |
| U5 | medium | can defer | Dashboard misses parts of the approved component contract | deferred |
| U6 | low | can defer | No cue that the data belongs to the signed-in user | deferred |
| U7 | low | can defer | Secondary text colour is 2.8:1 to 3.0:1 | deferred, then accepted by the owner on 2026-12-02 and closed in P7.4 |
| U8 | low | can defer | Narrow view: clipped nav link, small targets, 10 px labels | deferred |
| U9 | low | can defer | Focus is lost after "Submit for grading" | deferred, then accepted by the owner on 2026-12-02 and closed in P7.4 |
| U10 | low | can defer | Dark mode and theme toggle are not in the approved design | accepted as an addition, no code change |

#### U1 - Timer never turns amber or red (blocks release)

- Approved: `product-design-brief.md` section 3 and `product-design.md` section 3: normal = primary blue, amber under 5 minutes, red under 1 minute.
- Observed: the thresholds are computed correctly (`TestPage.jsx` sets `data-time-state` and the `--warning` / `--danger` classes at under 300 s and under 60 s), but the colour never changes. Measured computed styles for 25:00, 04:59 and 00:59 are identical: digits `rgb(17,105,59)`, ring stroke `rgb(30,158,87)`. Only the pulse animation appears at 00:59.
- Cause (static reading): `theme.css` lines 264-265 (`.timer-ring-value{stroke:var(--primary)}`, `.timer-digits{color:var(--primary-ink)}`) have the same specificity as the state rules in `styles.css` (`.timer-digits--warning`, `.timer-ring-value--danger`) and load later, so they win.
- Evidence: `20-test-timer-normal.png`, `20-test-timer-warning.png`, `20-test-timer-danger.png`, `62-narrow-test-timer.png`, `observations-desktop.json` (key `timer`).
- Why it blocks: the brief names the timer colour rule as the product's highest-pressure design decision, and the user gets no escalating warning before auto-submit.
- Note for the fix: the danger state also pulses opacity to 0.55 (`timerPulse`), which lowers text contrast; after the colour is restored, contrast in the danger state must be re-measured (brief section 7).
- Reproduce: sign in, open `/practice/7` for a MOCK_TEST attempt with `remainingSeconds` 299 or 59; inspect `.timer-digits`.

- Closure (P7.4, 2026-12-01, PR #44): `theme.css` now repeats the four timer state rules (`.timer-ring-value--warning`, `.timer-ring-value--danger`, `.timer-digits--warning`, `.timer-digits--danger`) after its base rules, so the state colours win. Regression test `timerColors.test.jsx` (red on CI before the fix, green after). After the fix the computed colours are green at 25:00, `rgb(138,83,0)` at 04:59 and `rgb(166,38,38)` at 00:59. Before/after evidence: `20-test-timer-*.png` and `after-U1-timer-*.png`, `observations-after-U1.json`. Residual point, not changed: the approved danger pulse lowers opacity to 0.55, which reduces text contrast at the trough (estimated about 2.7:1, not measured with a tool); open as a new finding if the owner wants it handled.

- Follow-up C2 (P7.4, 2026-12-02, PR #51, owner-approved): at the dimmest point of the danger pulse (opacity 0.55) the red digits measured 2.74:1 on the page background in light mode and 3.44:1 in dark mode (computed from the colours and the animation opacity). The pulse minimum in `styles.css` (`@keyframes timerPulse`) is now 0.85, giving 5.11:1 (light, page background; 4.99:1 on the lowest-contrast card colour) and 6.66:1 (dark). Behaviour change named and approved: the pulse is subtler but still present. Regression test `timerPulseContrast.test.jsx` (3 cases, red on CI before, green after). Real-browser check: the animation runs and the sampled minimum opacity is 0.85 (`observations-after-C2.json`, `after-C2-timer-dimmest.png`; before frame: `20-test-timer-danger.png`).

#### U2 - Keyboard focus is invisible on several controls (blocks release)

- Approved: brief section 7, full keyboard operation for taking a test; WCAG 2.4.7.
- Observed: pressing Tab onto "Log out", the theme toggle and question navigator buttons 2 to 5 matches `:focus-visible` but draws nothing (`box-shadow: none`, `outline: none`). Links and option radios do show a ring. Correction made during the fix (2026-12-01): the first pass wrongly counted any box-shadow as a ring; re-measured, "Next" and "Submit for grading" were also hidden (only a soft 5% drop shadow), and Question 1 showed only its green current-step shadow, not a focus ring.
- Cause (static reading): `theme.css` sets the focus ring as `:focus-visible{outline:none;box-shadow:var(--focus)}`, and later component rules (`.header-signout,.theme-toggle{box-shadow:none}`, the question-dot rules) override `box-shadow` with the same specificity.
- Evidence: `54-focus-logout.png`, `54-focus-themetoggle.png`, `54-focus-qdot2.png`, `54-focus-qdot1.png` (for contrast), `observations-focus-states.json`, tab order in `observations-keyboard-narrow.json` (key `testTabOrder`, entries marked `ring=false`).
- What works: answering by keyboard (arrow keys then Space) selected the option, and Next, Submit and the confirm buttons are reachable (`50-keyboard-test-answer-focus.png`, `51-keyboard-focus-ring-option.png`, `52-keyboard-submit-confirm.png`).

- Closure (P7.4, 2026-12-01, PR #45): one rule appended at the end of `theme.css` (`:is(a,button,input,select,textarea,summary,[tabindex]):focus-visible`, plus `.q-dot` and `.q-dot[aria-current="step"]`) sets `box-shadow:var(--focus)`. It is more specific than any single-class component rule and comes last, so the existing ring token is restored; no new visual style. Regression test `focusVisible.test.jsx` (7 cases, red on CI before, green after). Real-browser measurement after the fix: Log out, theme toggle, Next, Submit, Question 1 and Question 2 all show `rgba(47,125,225,0.35) 0 0 0 3px`. Before/after evidence: `54-focus-*.png` and `before-U2-focus-*.png` against `after-U2-focus-*.png`, `observations-before-U2-focus.json`, `observations-after-U2-focus.json`. Residual point, not changed: the ring is a 35% blue halo, whose contrast against the page background is low (estimated under 3:1, not measured); open as a new finding if the owner wants a stronger ring.

- Follow-up C1 (P7.4, 2026-12-02, PR #50, owner-approved): the focus ring was a 35% blue halo, estimated under 3:1. The `--focus` token is now a solid ring with a 2 px gap in the surface colour: `0 0 0 2px var(--surface), 0 0 0 4px #1F6FD6` in light mode (4.56:1 on the page background, 4.88:1 on white) and `#7DB2FF` in dark mode (8.6:1). The gap keeps the ring separated from filled green buttons. Behaviour change named and approved: the ring looks stronger (4 px solid instead of 3 px translucent). Regression test `focusRingContrast.test.jsx` (3 cases, red on CI before, green after). Real-browser measurement: all seven probed controls show the new ring (`observations-after-C1-focus.json`, `after-C1-focus-*.png`).

#### U3 - Primary colour is green, not the approved Blue Trust (blocks release)

- Approved: `product-design.md` section 3.2 selected Concept C, Blue Trust, and the brief section 3 says blue for actions and navigation, green only for positive signals (score improvement, correct-answer emphasis), not decoration.
- Observed: `theme.css` header says "one calm green palette" and defines `--primary:#1E9E57`. Buttons, links, active navigation, the logo, the Auth side panel, the hero headline, score numbers and the chart line are green. The prototype uses `--primary:#1B5FA0`. The heading typeface also differs (prototype: Fraunces serif display; app: Nunito), though the design record does not fix a typeface.
- Evidence: `01-login-default.png`, `10-dashboard-loaded.png`, `30-result-success.png`, `40-progress-loaded.png` against `00-prototype-dashboard.png`.
- Why it blocks: it contradicts the approved direction on every screen. This also removes the reason Concept C was chosen (primary distinct from the amber and red timer states): with green as the primary, normal vs correct vs success cannot be told apart by colour.
- Decision needed: the repository records no newer decision to adopt green. If the owner has made one, record it and reject this finding; otherwise the fix is a token change (`theme.css` `:root` and dark-mode token blocks) with no layout change.

- Decision (owner, 2026-12-02): rejected. The owner chose to keep the green palette as a newer decision that supersedes the Blue Trust direction in `product-design.md`. No code change. Consequence for the design record: `product-design.md` section 3.2 (Concept C, Blue Trust) no longer matches the product; updating it is a separate documentation task. Side effects acknowledged: with green as the primary, the brief's separation of primary (blue) from positive signals (green) does not hold, and normal, correct and success states share one hue.

#### U4 - White text on primary buttons is 3.45:1 (blocks release)

- Approved: brief section 7 and WCAG 1.4.3 (4.5:1 for normal text; 14.5 px bold is not large text).
- Observed: `.btn-primary` is white on `#1E9E57`, 3.45:1, on every primary action (Log in, Create account, Start full test, Next, Submit for grading, Back to Dashboard). The approved prototype primary `#1B5FA0` with white text measures 6.58:1.
- Evidence: `observations-keyboard-narrow.json` (keys `primaryBtn`, `ratios`), `02-login-error.png`, `21-practice-in-progress.png`.
- Relationship: resolved together with U3 if the primary token returns to the approved blue; otherwise it needs its own darker green.

- Closure (P7.4, 2026-12-02, PR #46): the green palette stays (U3 decision). `theme.css` gains `--primary-solid:#168049` (hover `#127340`, press `#0F5C34`) for solid fills that carry white text; in dark mode it aliases the existing primary tokens, whose dark text was not affected. The token is applied to primary and green buttons, the Next and Submit buttons, the current question number, the active filter chips, the active vocabulary filter and the audio play button. White on `#168049` is 4.98:1 (was 3.45:1 on `#1E9E57`). Regression test `buttonContrast.test.jsx` (7 cases, red on CI before, green after). Real-browser measurement: login button, Next and current question number all `rgb(22,128,73)` with white text, 4.98:1 (`observations-after-U4.json`). Before/after evidence: `02-login-error.png` and `21-practice-in-progress.png` against `after-U4-login.png` and `after-U4-practice.png`. Not changed: the brand icon, links and headings still use the lighter `--primary` (graphics or text on light surfaces; see U7 for the secondary text contrast).

#### U5 - Dashboard misses parts of the approved component contract (can defer)

- Approved: `product-design.md` section 2 lists the Dashboard contract: greeting, avatar, average score, attempt count, last-attempt recency, and two primary actions. Section 3.3 adds a proficiency band, but its marker formula is deferred to Chapter 6 pending OQ-004, so the missing band is not counted as a defect.
- Observed: the dashboard has average score, completed count and the actions, but no greeting, no avatar and no last-attempt recency. It adds a hero illustration, a daily tip banner and a five-card quick-access grid that are not in the contract.
- Evidence: `10-dashboard-loaded.png`, `observations-focus-states.json` (key `hasGreetingOrAvatar`: all false), `00-prototype-dashboard.png` (prototype screens: Login, Dashboard, Mock test, Result, Progress).
- Why it can defer: the missing items add no behaviour and do not block any journey.

#### U6 - No cue that the data belongs to the signed-in user (can defer)

- Approved: brief section 6, every screen showing user data must make clear the data belongs only to the logged-in user (FR-008, NFR-003).
- Observed: the header shows "Your TOEIC study space" and "Log out" but no email, name or avatar.
- Evidence: `observations-focus-states.json` (key `headerText`), `40-progress-loaded.png`.

#### U7 - Secondary text colour is 2.8:1 to 3.0:1 (can defer)

- Observed: `--ink-faint:#8A998D` on `#F5F8F4` is 2.79:1 and on white 2.99:1. It is used for the footer, the header tagline, "/ 990", "Oldest / Most recent" chart labels and section helper text (screenshots `10-dashboard-loaded.png`, `30-result-success.png`, `40-progress-loaded.png`).
- Why it can defer: the text is supplementary, not part of a core task. It is still below WCAG AA 4.5:1, so the owner may prefer to accept it.
- Evidence: `observations-keyboard-narrow.json` (key `ratios`).

- Closure (P7.4, 2026-12-02, PR #52): `--ink-faint` changed from `#8A998D` to `#617065` in light mode (4.89:1 on the page background, 5.23:1 on white, 4.74:1 on the second card colour) and from `#74857A` to `#86978B` in dark mode (the old dark value gave 4.33:1 on cards and 3.95:1 on the second card colour; the new one gives at least 5.01:1). Token-only change, so the footer, tagline, helper text, chart axis labels and small stat labels are all fixed. The text stays lighter than `--ink-soft`, so the hierarchy is kept. Regression test `fadedTextContrast.test.jsx` (7 cases, 5 red on CI before, green after). Real-browser check: footer and tagline compute to `rgb(97,112,101)` (`observations-after-U7.json`, `after-U7-dashboard.png`, `after-U7-progress.png`; before: `10-dashboard-loaded.png`, `40-progress-loaded.png`). The placeholder colour in inputs also uses this token and now passes as well.

#### U8 - Narrow view: clipped nav link, small targets, 10 px labels (can defer)

- Brief section 2: desktop-first, but usable on narrower viewports.
- Observed at 375 px: no horizontal scroll on any screen (scroll width equals client width), but the last header link is cut ("Vocabular"), header and delete controls are 36-38 px high (below 44 px), the stat labels on Dashboard and Progress render at 10-10.5 px, and the question radio inputs are 18 px (the whole option card is clickable).
- Evidence: `62-narrow-test-timer.png`, `61-narrow-dashboard.png`, `64-narrow-progress.png`, `60-narrow-login.png`, `63-narrow-result.png`, `observations-keyboard-narrow.json` (key `narrow`).

#### U9 - Focus is lost after "Submit for grading" (can defer)

- Observed: pressing Enter on "Submit for grading" shows the confirm group ("You have 4 unanswered questions...") but `document.activeElement` becomes `BODY`, so a keyboard user must tab again from the page top to reach "Keep working" or "Submit anyway". The journey is still possible, only inefficient.
- Evidence: `52-keyboard-submit-confirm.png`, `observations-keyboard-narrow.json` (key `afterSubmitFocus`).

- Closure (P7.4, 2026-12-02, PR #53): behaviour change approved by the owner. When the unanswered-questions confirmation appears, focus moves to its first button, "Keep working" (the safe choice, so a stray Enter does not submit). After "Keep working", focus returns to "Submit for grading". Nothing changes on first render, and the confirmation is shown only when questions are unanswered, so the all-answered path is untouched. Implemented with two refs and one effect in `TestPage.jsx`. Regression test `TestPageSubmitFocus.test.jsx` (3 cases; 2 red on CI before, green after; the third guards that focus is not stolen on first render). Real-browser check by keyboard: Enter on Submit gives focus `Keep working`, Enter again gives `Submit for grading`, Enter again gives `Keep working` (`observations-after-U9.json`, `after-U9-confirm-focus.png`; before: `52-keyboard-submit-confirm.png`, focus on BODY). Not covered: screen reader announcement of the group label.

#### U10 - Dark mode and theme toggle are not in the approved design (can defer)

- Observed: a theme toggle and a full dark palette exist (`theme.js`, `theme.css`). Neither the design record nor the brief mentions them. This review did not audit dark-mode contrast.
- Decision needed: keep as an accepted addition, or remove. Recorded here so that it is a conscious decision, not an unreviewed visual direction.

### Required states exercised

Each cell is a screenshot in `evidence/p7.4/`; "n/a" means the brief defines no such state for the screen.

| Screen | Loading | Empty | Error | In-progress | Success |
|---|---|---|---|---|---|
| Login | `03` | n/a | `02` (generic message, no field named) | n/a | not captured (sign-in redirects; covered by the tests) |
| Register | not captured | n/a | `05` (inline field errors from a 422), `06` (email taken) | n/a | not captured |
| Forgot password | not captured | n/a | not captured | n/a | `08` (generic confirmation) |
| Dashboard | `11` | `12` | `13` | n/a | `10` |
| Part practice | `22` | not exercised (needs a Part with no questions) | `23` | `21` (no timer) | `52` (submit confirmation) |
| Mock test | `22` | n/a | resume of an existing attempt not exercised | `20-*` (timer at 25:00, 04:59, 00:59) | auto-submit at 00:00 not exercised |
| Grading result | `31` | n/a | `32`; per-question explanation failure and Retry visible in `30` (Question 3) | n/a | `30` |
| Progress | `42` | `41` | `43` | n/a | `40` |
| Delete attempt | not captured | n/a | not exercised | `44` (confirmation, focus on Cancel, Escape closes) | removal not exercised |

Gaps to be honest about: Register loading, Forgot-password loading, mock-test auto-submit at zero, resuming an existing mock test, and an empty Part were not exercised in this pass. They are covered by unit tests but have no screenshot here.

### What already matches the approved design

- Timer thresholds in code are under 300 s (amber) and under 60 s (red), exactly as in the brief; the timer is exposed with `role="timer"` and an accessible label; part practice shows no timer.
- Reduced motion is respected: with `prefers-reduced-motion: reduce` the danger pulse is `none` and the ring transition is about 0 s (`observations-desktop.json`, key `reducedMotionDanger`).
- Login and register inputs have associated labels and `autocomplete` values; the login error is generic and does not name a field (`02-login-error.png`).
- The delete confirmation is a modal dialog, takes focus on Cancel, and closes on Escape (`44-progress-delete-confirm.png`); delete buttons have descriptive labels.
- No screen has horizontal overflow at 375 px.

### Next step

Decisions are in the table above. Fix order for the accepted ones: U1 and U2 (small CSS diffs, one test each where the behaviour can be asserted), then U3 and U4 together as one token change, then the deferrable items. After each fix, before/after screenshots are stored as `evidence/p7.4/after-*.png`. The owner also confirms the final UI against the approved design.

### P7.4 outcome (2026-12-02)

- Fixed and merged: U1 (PR #44), U2 (PR #45), U4 (PR #46), U7 (PR #52), U9 (PR #53). Rejected: U3 (owner keeps the green palette; recorded in `product-design.md` section 6 and the design brief section 3, PRs #47 and #48). Kept without code change: U10.
- Follow-ups to earlier closures, fixed and merged: C1 (stronger focus ring, PR #50) and C2 (red timer text at the pulse trough, PR #51). They are no longer open points.
- Deferred, still open (owner chose not to fix them in P7.4): U5 (Dashboard greeting, avatar and recency), U6 (no signed-in identity cue), U8 (narrow view: clipped "Vocabulary" link, 36 to 38 px targets, 10 px labels). U8 has the most impact on users of the three.
- Not covered in this pass: Register and Forgot-password loading states, mock-test auto-submit at 00:00, resuming a mock test, an empty Part, real backend data and latency.
- Owner review: the project owner reviewed the final UI against the approved design on 2026-12-02.

