# EngCoach Test Report (P8.4)

Status: **Approved by the owner on 2026-12-10 as a record of the evidence.** The owner still compares it with a run of their own and decides what the open items mean for delivery (section 8).

## 1. Overall status

**No gate failed and no test is red. The record is partial: three of the eight commands could not run in the drafting environment, so G1, G4, G6 and G7 rest on CI output alone.** G4 and G5 are met by inference from class results (see section 4), and G8 rests on one `gh` line. The commit tested is `66c1eca4a78b0bbfe5300f95ad5b325e5bc3a6af` (main; the local checkout was at the same commit, `git rev-parse HEAD`). One fresh CI run on that commit passed all four jobs, and the frontend commands passed again in this session's own shell. No test or production code was changed in this step.

Sources of evidence, in order of precedence: observed command output; the approved test strategy (`test-strategy.md`); the owner's decisions; AI suggestions (none used as evidence).

## 2. Environment

| Item | Drafting session (local) | GitHub Actions (CI) |
|---|---|---|
| OS | Linux 6.18 | `ubuntu-latest` |
| Java / Maven | OpenJDK 21.0.12.1 / Maven 3.9.11, installed but cannot download dependencies | Temurin 21, Maven (runner image `ubuntu-26.04` for `ubuntu-latest`, from the job log) |
| Node / npm | Node v22.23.4 / npm 10.9.9 (strategy asks for Node 20 or later) | Node 20 |
| Database | none | H2 in memory (default job); throwaway `mysql:8.0` service container (MySQL job, E2E job) |
| Docker | CLI 29.9.3 installed, no daemon (`docker ps` fails) | service containers available |
| Browser | Google Chrome at `/usr/bin/google-chrome`; Playwright browser cache not used | Chromium installed by `npx playwright install --with-deps chromium` |
| Network | `repo.maven.apache.org` does not resolve; npm registry works | full access to the package registries |

## 3. Per-command results

Times are UTC. "Local" means run in the drafting session's shell during this step (shell output of this session, at commit `66c1eca`; the outputs are quoted here, not attached as files). "CI" means the workflow run `48293829839` on commit `66c1eca`, triggered in this step so that it is a fresh run and not an older one. The run id, the event (`workflow_dispatch`), the start (2026-12-09T11:40:49Z), the end (11:42:40Z) and the job ids come from the GitHub run metadata read with `gh api`; the result lines come from the job logs, which were downloaded and read.

| # | Command (strategy section 8) | Where, when | Observed result | Status |
|---|---|---|---|---|
| C1 | `cd BE && mvn --batch-mode --no-transfer-progress test` | Local, 11:41:06Z | `[FATAL] Non-resolvable parent POM for com.engcoach:engcoach-backend:0.1.0-S1: ... Could not transfer artifact org.springframework.boot:spring-boot-starter-parent:pom:3.3.4 from/to central (https://repo.maven.apache.org/maven2): repo.maven.apache.org: Name or service not known`, exit 1 | **Blocked** (local) |
| C1 | same command | CI job 148267938753 (`Backend tests (Java 21 / Maven)`) | `Tests run: 203, Failures: 0, Errors: 0, Skipped: 0` and `BUILD SUCCESS`; 44 test classes, no class line with a failure, error or skip | **Passed** (CI) |
| C2 | `cd BE && mvn --batch-mode -Dtest=ConcurrentSubmitTest test` | Local, 11:41:14Z | same `Non-resolvable parent POM` error, exit 1 | **Blocked** (local) |
| C2 | same command, as its own command | CI | not run as a separate command. The class ran inside C1 and in the MySQL job: the class line `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` for `com.engcoach.attempts.ConcurrentSubmitTest` | **Not run** (isolated command); class result seen in C1 |
| C3 | `cd BE && mvn --batch-mode -Dtest=OpenApiContractTest test` | Local, 11:41:16Z | same `Non-resolvable parent POM` error, exit 1 | **Blocked** (local) |
| C3 | same command, as its own command | CI | not run as a separate command. Inside C1, the class line `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` for `com.engcoach.contract.OpenApiContractTest` | **Not run** (isolated command); class result seen in C1 |
| C4 | `cd FE && npm ci && npm test` | Local, 11:41:17Z to 11:42:03Z | `npm ci` exit 0; `Test Files  30 passed (30)`, `Tests  232 passed (232)`, duration 39.66 s, exit 0 | **Passed** (local) |
| C4 | same command | CI job 148267938697 (`Frontend tests and production build (Node 20)`) | `Test Files  30 passed (30)`, `Tests  232 passed (232)` | **Passed** (CI) |
| C5 | `cd FE && npm run build` | Local, 11:42:03Z | `✓ 65 modules transformed.` ... `dist/assets/index-BFTOz07H.js   252.53 kB`, `✓ built in 1.36s`, exit 0 | **Passed** (local) |
| C5 | same command | CI job 148267938697 | `✓ built in 1.01s` | **Passed** (CI) |
| C6 | MySQL persistence subset (strategy section 8; run by the CI job as `mvn ... -Dtest='AnswerUniquenessTest,AttemptIndexesTest,LongTextColumnsTest,AuthRegistrationRaceTest,ConcurrentSubmitTest' -Dspring.datasource.url=jdbc:mysql://127.0.0.1:3306/engcoach_test?... test`) | Local | not attempted. Strategy section 8: MySQL and E2E run only on CI. Environment fact: no MySQL and no Docker daemon (`docker ps`: `failed to connect to the docker API at unix:///var/run/docker.sock`) | **Not run locally** (CI-only by design) |
| C6 | same | CI job 148267938379 (`Backend persistence tests on MySQL`) | `HikariPool-1` to `HikariPool-4` each `Added connection com.mysql.cj.jdbc.ConnectionImpl`; no H2 connection in the log; `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. One of the eight, `LongTextColumnsTest`, is a reflection check that opens no connection | **Passed** (CI) |
| C7 | `cd e2e && npm ci && npx playwright test` with backend and frontend started first | Local | not attempted. Strategy section 8: E2E runs only on CI. Environment fact: it needs the backend, which cannot be built here (C1) | **Not run locally** (CI-only by design) |
| C7 | same, as the CI job `End-to-end journey (Playwright, Chromium)` | CI job 148267938877 | `backend answered with 401`, `parts loaded: 7`, `frontend answered with 200`, `Running 1 test using 1 worker`, `✓  1 [chromium] › main-journey.spec.js:17:1 › a learner registers, logs in, practises Part 5, sees the result and finds it in the history (2.0s)`, `1 passed (2.5s)`. The job builds the backend jar with `-DskipTests` (`Tests are skipped.` in the log), so this result is the scenario only | **Passed** (CI) |
| C8 | `gh run list --branch main --limit 1 --json conclusion,headSha` (gate G8) | Local, after the CI run | `[{"conclusion":"success","headSha":"66c1eca4a78b0bbfe5300f95ad5b325e5bc3a6af"}]` | **Passed** |

Key backend class results from C1 (same CI log; each class line also carries a `Time elapsed` field that is not repeated here), each `Failures: 0, Errors: 0, Skipped: 0`: `AttemptTimingAndAccessTest` 4, `ExpiredTokenRouteTest` 2, `OpenApiSecurityTest` 2, `UserDataIsolationTest` 2, `AiFailureKeepsScoreTest` 4, `NoRealAiCallGuardTest` 2, `EmailCaseInsensitivityTest` 3, `PasswordLengthLimitTest` 6, `OpenApiContractTest` 3, `ExplanationTimeoutTest` 2, `AttemptsControllerTest` 51, `JwtServiceTest` 5.

What "Passed (CI)" means here: each result was read from the job log of the run above, not from a summary. The author states that each command was run once and not repeated, so flakiness was not measured (the logs themselves do not show the number of runs). Main was re-checked on 2026-12-10: `gh api repos/Thuyan7/engcoach./commits/main` still returns `66c1eca4a78b0bbfe5300f95ad5b325e5bc3a6af`, so the evidence still refers to the current head.

## 4. Release gates

A release candidate is a commit on `main`; the commit evaluated is `66c1eca`.

| Gate | Condition | Result | Evidence line |
|---|---|---|---|
| G1 | Backend tests: 0 failures, 0 errors, 0 skipped | **Met** (CI evidence only; local command Blocked) | CI run 48293829839, job 148267938753: `Tests run: 203, Failures: 0, Errors: 0, Skipped: 0`; no `@Disabled` in `src/test` (search: 0 matches) |
| G2 | Frontend tests: 0 failed | **Met** | local `Test Files  30 passed (30)`, `Tests  232 passed (232)`; CI the same |
| G3 | Frontend production build succeeds | **Met** | local `✓ built in 1.36s`, exit 0; CI `✓ built in 1.01s` |
| G4 | Contract: endpoints and security requirements match | **Met by inference from the G1 run.** The G4 command itself (`-Dtest=OpenApiContractTest`) was not run, locally or on CI | class lines in run 48293829839: `OpenApiContractTest` 3 passed; `OpenApiSecurityTest` (test N4, security requirements) 2 passed |
| G5 | All P0 tests pass (named tests of K1 to K8 plus N1 to N7) | **Met at class level, by inference.** The P0 list that strategy section 10 says must be kept in the evidence file is written in `chapter-08-ai-for-software-testing/evidence/p8.4-p0-list.md` (added with this report) | The 12 backtick-named test methods and the 7 named classes of strategy section 4 (K1 to K8), and the 5 quoted frontend titles, were all found in the test sources at this commit (0 missing); their classes passed with 0 skipped. N1 to N7 are in `AttemptTimingAndAccessTest`, `ExpiredTokenRouteTest`, `OpenApiSecurityTest`, `UserDataIsolationTest`, `AiFailureKeepsScoreTest`, `NoRealAiCallGuardTest` and `sessionExpiryMidTest.test.jsx` (all passed). Limit: pass is read per class, not per method (the CI console prints class lines only), so no named method was seen passing on its own |
| G6 | MySQL persistence subset passes | **Met** (CI only) | job 148267938379: `Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`; seven of the eight ran against MySQL (only MySQL connections in the log); `LongTextColumnsTest` is a reflection check |
| G7 | E2E main journey passes | **Met** (CI only; one scenario, Chromium, desktop; the backend jar was built with `-DskipTests`) | job 148267938877: `1 passed (2.5s)` |
| G8 | CI is green on the release commit | **Met**, as shown by one `gh` line; the four job results were read separately from their logs | `gh run list --branch main --limit 1` returned `conclusion: success`, `headSha 66c1eca...`. It returns the newest run on main of any workflow or event, here the dispatch of this step. A merge that changes only documents does not start CI (workflow path filter), so without the dispatch the newest push-triggered run would be older than this commit |
| G9 | No real AI call from tests | **Met** | `NoRealAiCallGuardTest`: `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`; the AI tests use a local fake server (`127.0.0.1`) |

No gate is "Not met" or "Not verified". Gates G1, G4, G6 and G7 rest on CI output alone because the commands could not run locally (G6 and G7 are CI-only by design). The gates say what was run, not how much is covered: strategy section 11 lists what is not tested, and N9 is one Chromium scenario, so the Test catalog, mock test, reset, vocabulary and mistakes flows are not driven end to end.

## 5. Open defects and open items

No test is red, and no defect found by the tests is open.

| ID | Item | Severity (proposed, owner decides) | Related ID | Status |
|---|---|---|---|---|
| D1 | Passwords over 72 bytes were accepted and silently cut by BCrypt | Medium | E6, K11 | **Fixed and covered** (PR #70, CI run 48056768716); listed for the record. Accounts created before the fix keep their cut passwords (not migrated) |
| O1 | The reset-password page shows only the generic server text ("One or more fields are invalid.") when the new password is over 72 bytes | Low | E6, K11 | Open, follow-up |
| O2 | The vocabulary word lookup (`HttpWordLookupSource`) calls two outside hosts; N7 does not guard it (its test uses a mock) | Low | K3 | Open, not guarded |
| O3 | Surrounding spaces in an email were not tested (ND2 says reject, not trim); the race of two registrations in different letter case depends on the database collation | Low | E5, K11 | Open, not tested |
| O4 | `npm audit` on the frontend: 9 vulnerabilities in total (4 moderate, 3 high, 2 critical); with `--omit=dev`: 2 (1 moderate, 1 high). Not triaged and not related to a strategy risk | Unrated until triaged | none | Open, not examined |
| O5 | None of the new P8.3 tests was shown failing against broken production code (forbidden in P8.3); E6 has a before-and-after from the probe run only | Information | P8.3 | Accepted limitation of the method |
| O6 | The probe branch `probe/e6-long-password` still exists on GitHub | Housekeeping | E6 | Open, owner to delete |

## 6. Blocked and not run

| Item | Reason | Next command, once the environment is ready |
|---|---|---|
| C1, C2, C3 local | Maven cannot resolve the parent POM: `repo.maven.apache.org: Name or service not known` in this environment. The block was not worked around | with internet access to Maven Central: `cd chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend && mvn --batch-mode --no-transfer-progress test`, then `mvn --batch-mode -Dtest=ConcurrentSubmitTest test` and `mvn --batch-mode -Dtest=OpenApiContractTest test` |
| C2, C3 as separate CI commands | CI runs the whole suite only | the same two commands locally |
| C6 local | CI-only by design (strategy section 8: no Docker for local commands). No MySQL here | read the CI job `Backend persistence tests on MySQL` in the run above; to run it yourself you need a MySQL 8 you install yourself, then the C6 command with `-Dspring.datasource.password=<your value>` |
| C7 local | CI-only by design; also needs the backend (C1 blocker) and a database | read the CI job `End-to-end journey (Playwright, Chromium)`; manual steps are in `taskflow-app/e2e/README.md` |
| Repeat runs for flakiness | one run per command in this step | rerun the CI workflow (`gh workflow run engcoach-ci.yml --ref main`) a few times and compare |

## 7. How to confirm this report

Run on your machine: C4 and C5 in `taskflow-app/frontend` (`npm ci && npm test`, `npm run build`), C1 to C3 in `taskflow-app/backend/engcoach-backend`, and read the CI run at `https://github.com/Thuyan7/EngCoach./actions/runs/48293829839`. If a number differs from this report, the report is wrong, not your run.

## 8. Decision of the owner

Recorded 2026-12-10 (the owner's own words, summarised): open items O1, O2, O3 and O4 are **accepted as limitations**; they do not block delivery. They stay listed in section 5 as open and are not fixed or tested by this report.

O6 (the probe branch `probe/e6-long-password`) is housekeeping, not a limitation. The owner asked for it to be deleted, but the drafting environment cannot delete branches (GitHub API write refused by the proxy). The owner deletes it on GitHub.
