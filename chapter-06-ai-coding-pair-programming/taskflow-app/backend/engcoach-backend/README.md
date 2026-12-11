# EngCoach backend

Spring Boot REST API for EngCoach, a TOEIC Listening & Reading practice app. It handles registration and login (JWT), the Test catalog, attempts (Part practice and timed Tests), automatic scoring, AI explanations for wrong answers, history and statistics, mistakes, streak and vocabulary.

Scope: TOEIC Listening and Reading only. Writing, Speaking and adaptive learning are not implemented.

Parent documents: [project README](../../../../README.md), [developer guide](../../../../chapter-09-ai-documentation-communication/docs/developer-guide.md), [API contract](../../../../chapter-05-ai-for-software-design-architecture/design/openapi.yaml).

## Prerequisites

| Tool | Version | Source |
|---|---|---|
| JDK | 21 | `pom.xml` (`java.version`) |
| Maven | 3.x (version not pinned in the repo) | not pinned |
| MySQL | 8 | CI uses `mysql:8.0` |

## Run locally

1. Start MySQL and create the database: `CREATE DATABASE engcoach;`. The connection URL has no auto-create option, so the database must exist. The `dev` profile connects as `root` with password `1234`; set `DB_PASSWORD` (and `DB_USERNAME`) if your account differs.
2. From this folder, start the API with the `dev` profile. The profile supplies a local database password (`1234`), a development-only JWT secret, sample questions and generated Tests, and prints password reset tokens to the log.

```bash
cd chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

```powershell
cd chapter-06-ai-coding-pair-programming\taskflow-app\backend\engcoach-backend
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

The API listens on `http://localhost:8080` (`PORT` changes it). Routes have no `/api` prefix, for example `POST /auth/login`.

Status of this section: **Not run** in the environment where this document was written (Maven Central and MySQL are not reachable there). The commands and variable names were checked against `pom.xml`, `application.yml` and `application-dev.yml`.

First run and Tests: the repository has no pre-generated Test files (`question-bank/generated/test-*.json`), so the Test catalog starts empty. The `dev` profile loads the bundled question bank `toeic-mock-bank.json` (200 questions). What the Practice page shows with only that data was **not verified**. To create Tests, use the question generator (`../../tools/question-generator/README.md`): from that folder run `python3 -m qgen.cli generate --tests 1 --mock --out out --work work`, then `python3 -m qgen.cli publish --out out` (copies `test-01.json` into `question-bank/generated/`), then restart the backend. `--mock` text is meaningless and only exercises the pipeline. Both generator commands were run on 2026-12-11 and completed (`Đề 01: 200 câu, 0 lỗi cấu trúc`).

Never use the `dev` profile in a deployment: it has a public JWT secret and a weak database password.

## Configuration

Set these as environment variables. Outside the `dev` profile the application stops at startup if `DB_PASSWORD` or `JWT_SECRET` is missing.

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/engcoach` | Database address |
| `DB_USERNAME` | `root` | Database account |
| `DB_PASSWORD` | none (`1234` in `dev`) | Database password |
| `JWT_SECRET` | none (a development value in `dev`) | Signing key, at least 32 characters |
| `CORS_ALLOWED_ORIGINS` | empty | Comma-separated browser origins allowed to call the API. Empty means none; local development uses the Vite proxy instead |
| `ANTHROPIC_API_KEY` | empty | Key for AI explanations. Empty means every explanation is reported as unavailable; scoring is not affected |
| `ANTHROPIC_MODEL` | `claude-3-5-haiku-latest` | Model name sent to the provider (the name was not checked against the provider) |
| `ANTHROPIC_TIMEOUT` | `10s` | Limit for one explanation call |
| `ANTHROPIC_SUBMIT_BUDGET` | `20s` | Total time one submit may spend on explanations; the rest stay unavailable and can be retried |
| `ENGCOACH_SEED_SAMPLE_QUESTIONS` | `false` (`true` in `dev`) | Load the sample question bank |
| `ENGCOACH_IMPORT_GENERATED_TESTS` | `false` (`true` in `dev`) | Import `test-*.json` files made by the question generator |
| `ENGCOACH_REFRESH_GENERATED_TESTS` | `false` (`true` in `dev`) | Update an existing Test with the same title (after regenerating audio) |
| `PORT` | `8080` | HTTP port |

The database schema is created and updated by Hibernate (`ddl-auto: update`); there are no migration scripts. Do not commit keys or passwords. The repository has no backend `.env.example`; this table is the reference.

## Test

```bash
mvn --batch-mode --no-transfer-progress test        # all tests, H2 in memory
```

Last observed result on CI (commit `66c1eca`, 2026-12-09): `Tests run: 203, Failures: 0, Errors: 0, Skipped: 0`. It was not run locally in the environment of this document; see [the test report](../../../../chapter-08-ai-for-software-testing/docs/test-report.md). The MySQL subset (5 classes, 8 tests) runs only in the CI job `Backend persistence tests on MySQL`.

## Source layout (`src/main/java/com/engcoach`)

| Package | Responsibility |
|---|---|
| `auth` | registration, login, password reset, JWT issue and check |
| `attempts` | start, save answers, submit, grading, score estimate, history, statistics, mistakes |
| `tests` | Test catalog (Tests, Parts of a Test, question groups) |
| `parts` | question bank, Part practice, seed and import of questions |
| `ai` | server-side call to the AI provider for explanations |
| `vocab` | saved words, word lookup, flashcard order |
| `streak` | study streak |
| `config` | security configuration, JWT filter |
| `common` | exceptions, `GlobalExceptionHandler` (RFC 9457 errors), validation helpers |

Resources: `src/main/resources/application.yml`, `application-dev.yml`, `question-bank/` (sample and mock question files).

## More

- Error format and conventions: [developer guide](../../../../chapter-09-ai-documentation-communication/docs/developer-guide.md).
- Per-slice implementation notes: the `SLICE-*-NOTES.md` files in this folder.
- Backend audit at an earlier baseline: `BACKEND_AUDIT.md` (dated 2026-11-01, may be out of date).
- Question bank sources: `QUESTION_BANK_ATTRIBUTION.md`.
