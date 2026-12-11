# EngCoach developer guide

For a developer who must run, understand and extend EngCoach. Related: [project README](../../README.md), [backend README](../../chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend/README.md), [frontend README](../../chapter-06-ai-coding-pair-programming/taskflow-app/frontend/README.md), [handover](project-handover.md).

Terminology: a **Test** is a published set of questions in the catalog; an **attempt** is one learner's run through a Test or some of its Parts; a **Part** is one of the seven TOEIC Parts; a **question** belongs to a Part; the **score** is the estimate computed from an attempt. The UI calls a full seven-Part timed attempt a **Full Test**; the code and the test documents call it `MOCK_TEST` or "mock test". They are the same thing.

## 1. Architecture in one page

```
React SPA (Vite) --JSON over HTTP--> Spring Boot API (one monolith) --JDBC--> MySQL
                                            \--HTTPS--> Anthropic API (explanations only, server side)
```

- One Spring Boot application owns all business logic (ADR-002). The browser never talks to the database or the AI provider.
- The routes have **no `/api` prefix** (for example `POST /auth/login`). Architecture documents written before implementation show `/api/...`; the code and `openapi.yaml` do not (see conflicts in the handover).
- Authentication is stateless JWT (ADR-003). Data is isolated per user in the service layer.
- Source of truth for decisions: [software-architecture.md](../../chapter-05-ai-for-software-design-architecture/docs/software-architecture.md) and ADR-001 to ADR-004 in [`docs/decisions`](../../chapter-05-ai-for-software-design-architecture/docs/decisions/).

## 2. Layering and packages

Each feature package under `backend/engcoach-backend/src/main/java/com/engcoach` follows the same shape:

| Layer | Examples | Rule |
|---|---|---|
| Controller | `AttemptsController`, `AuthController` | maps HTTP to calls, validates input with Bean Validation, no business logic |
| Service | `AttemptsService`, `AttemptGradingService`, `AuthService` | business rules, user scoping, time rules |
| Repository | `AttemptRepository`, `QuestionRepository` | Spring Data JPA; queries filtered by user id |
| Entity | `Attempt`, `Answer`, `Question`, `User` | JPA mappings |
| DTO | `attempts/dto`, `auth/dto` | request and response shapes |

Packages: `auth`, `attempts`, `tests`, `parts`, `ai`, `vocab`, `streak`, `config`, `common`.

## 3. Data model

Diagram: [`data-model.mmd`](../../chapter-05-ai-for-software-design-architecture/design/data-model.mmd) (Mermaid). Core tables: `users`, `password_reset_tokens`, `questions`, `attempts`, `answers`, plus Test catalog tables and vocabulary and streak tables. Notes verified in code and tests:

- The schema is created by Hibernate (`ddl-auto: update`); there is no migration tool. Indexes and the unique `(attempt_id, question_id)` on `answers` come from entity annotations and are covered by persistence tests.
- Foreign keys are **not** declared (finding R7, deferred).
- Remaining time of a Test is computed on the server from `started_at` and `time_limit_seconds` (7200 s for a Full Test; Part practice has no limit).

## 4. API reference

The contract is [`openapi.yaml`](../../chapter-05-ai-for-software-design-architecture/design/openapi.yaml); do not copy it by hand. A contract test (`OpenApiContractTest`) compares endpoints with the code, and `OpenApiSecurityTest` checks the security requirements. Endpoint groups: `/auth`, `/parts`, `/tests`, `/attempts`, `/streak`, `/vocab`. Everything except the four `/auth` routes `register`, `login`, `forgot-password`, `reset-password` requires `Authorization: Bearer <token>`.

## 5. Authentication and JWT flow

1. `POST /auth/register` or `/auth/login` returns a bearer token and its expiry.
2. The token holds the user id as subject, signed with `JWT_SECRET` (at least 32 characters), valid 3 hours, with no refresh token.
3. `JwtAuthenticationFilter` verifies each request. An invalid or expired token gives 401 (`RestAuthenticationEntryPoint`).
4. Services use the id from the token, never an id from the request, so another user's attempt gives 403.
5. Passwords are hashed with BCrypt; a password over 72 bytes is rejected with 422 (found by testing, finding E6).
6. Password reset: a token valid 30 minutes is stored as a hash. No email provider exists; with `engcoach.auth.log-reset-token=true` (the `dev` profile) the raw token is printed in the log.

## 6. Error format (RFC 9457)

All errors are `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`, built in `common/GlobalExceptionHandler`. `type` values start with `https://engcoach.app/problems/` (an identifier, not a live page). Validation errors return 422 with `fieldErrors`.

| Situation | Status | Exception |
|---|---|---|
| Wrong credentials | 401 | `InvalidCredentialsException` |
| Email already registered | 409 | `EmailAlreadyRegisteredException` |
| Reset token invalid or expired | 410 | `InvalidOrExpiredResetTokenException` |
| Attempt or Test not found | 404 | `AttemptNotFoundException`, `TestNotFoundException` |
| Another user's attempt | 403 | `AttemptAccessDeniedException` |
| Answer after time ran out; wrong attempt state | 409 | `AttemptTimeExpiredException`, `AttemptNotInProgressException`, `AttemptNotSubmittedException` |
| Invalid answer, unsupported attempt type, Part without questions, invalid input | 422 | `InvalidAnswerException`, `UnsupportedAttemptTypeException`, `PartHasNoQuestionsException`, validation |

(List read from the handler; other handlers for vocabulary and explanation retry exist in the same class.) An AI failure is not a request failure: the score is returned and the answer's explanation is marked unavailable.

## 7. How to add an endpoint

1. Change `openapi.yaml` first (path, schema, security, errors).
2. Add DTOs in the feature's `dto` package, a controller method, a service method and, if needed, a repository query that filters by user id.
3. Throw a specific exception for each failure and map it in `GlobalExceptionHandler`.
4. Update the frontend client in `frontend/src/api`.
5. Add tests (section 9) and run the contract test; it fails when code and `openapi.yaml` drift.

## 8. How to add an entity

Add the `@Entity` and repository in the feature package, give it a user id if it holds user data, add indexes in the entity annotations, and add a persistence test. Because `ddl-auto: update` only adds, a rename or drop needs a manual database change; decide this before adding the entity.

## 9. Running each test layer

| Layer | Command | Notes |
|---|---|---|
| Backend unit, API slice, persistence, contract (H2) | `mvn --batch-mode test` in `backend/engcoach-backend` | 203 tests on CI, 2026-12-09 |
| One class | `mvn --batch-mode -Dtest=OpenApiContractTest test` | |
| MySQL subset | CI job `Backend persistence tests on MySQL` | needs a MySQL service; not run locally |
| Frontend | `npm ci && npm test` in `frontend` | 30 files, 232 tests, run 2026-12-10 |
| Frontend build | `npm run build` | |
| End to end | `npx playwright test` in `e2e` | CI only; setup in `e2e/README.md` |
| Question generator | `python3 -m unittest discover -s tests -t .` in `tools/question-generator` | 42 tests, run 2026-12-10 |

Strategy, gates and evidence: [test-strategy.md](../../chapter-08-ai-for-software-testing/docs/test-strategy.md), [test-report.md](../../chapter-08-ai-for-software-testing/docs/test-report.md).

## 10. Conventions in use

- Tests: `@SpringBootTest` with `@AutoConfigureMockMvc` and H2, unique emails per test, the clock controlled through stored `started_at` (no sleeps), a local fake HTTP server instead of the real AI provider (a guard test fails if a test configures a real key).
- Naming: backend tests `methodUnderTest_condition_expectedResult`; frontend tests `*.test.jsx` next to the page.
- Errors: a specific exception per failure, one handler class.
- One pull request per change, CI must pass; documents-only changes do not trigger CI.
- Secrets only through environment variables; CI uses throwaway values.
- Never call the real AI service from automated tests.

## 11. CI

`.github/workflows/engcoach-ci.yml`: `backend` (H2), `backend-mysql`, `frontend` (tests and build), `e2e` (Playwright, Chromium, real backend, MySQL and Vite dev server). It runs on pushes to `main` and `feat/develop` and on pull requests touching backend, frontend, e2e or the workflow file, and on manual dispatch.
