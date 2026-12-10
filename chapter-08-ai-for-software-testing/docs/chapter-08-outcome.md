# Chapter 8 outcome: AI for software testing

Period: 2026-12-05 to 2026-12-10. Commit evaluated: `66c1eca4a78b0bbfe5300f95ad5b325e5bc3a6af`.

## Steps and outputs

| Step | What was done | Output | Approved |
|---|---|---|---|
| P8.1 Design the test suite | Risk register K1 to K16, layer map, commands, evidence rules, release gates G1 to G9 | `docs/test-strategy.md` sections 1 to 13 | 2026-12-05 |
| P8.2 Edge-case matrix | Edge cases, owner decisions ND1 to ND6, cut line | `docs/test-strategy.md` section 14 | 2026-12-05 |
| P8.3 Risk-based tests | 14 planned tests written, one risk group per pull request; MySQL and end-to-end CI jobs added | tests in the app, `evidence/p8.3-*.md`, section 15 | pull requests #61 to #75 |
| P8.4 Run and record evidence | Fresh CI run, local frontend run, release gates judged one by one | `docs/test-report.md`, `evidence/p8.4-p0-list.md` | 2026-12-10 |

## Results (from `docs/test-report.md`)

- Backend: 203 tests, 0 failures, 0 errors, 0 skipped (CI). MySQL subset: 8 tests, 0 failures. Frontend: 30 files, 232 tests, build succeeds (CI and local). End-to-end: 1 scenario passed (CI, Chromium).
- Release gates: no gate Not met. G1, G4, G6, G7 rest on CI output alone; G4 and G5 are met by inference from class results.
- Overall status of the record: **partial**, because the backend, MySQL and end-to-end commands could not run in the drafting environment (Maven Central unreachable, no Docker daemon).
- One defect found by the tests and fixed with the owner's approval: passwords longer than 72 bytes were silently cut by BCrypt (E6, now rejected with 422).

## Accepted limitations (owner decision 2026-12-10)

O1 reset page shows only a generic message for a too-long password; O2 vocabulary word lookup is not guarded against a real network call; O3 surrounding spaces in an email and a registration race in different letter case are untested; O4 `npm audit` findings are not triaged. They do not block delivery.

## What was learned about working with AI on tests

- Status comes from observed output. Several first readings were wrong and were corrected by logs (the E6 "500" turned out to be silent truncation; two risk IDs were mislabelled and fixed).
- A test failing for a reason inside the test (N3 fake server) is a test bug, not an application bug, and was fixed as such.
- An independent reviewer checking every number against the raw logs found wording that was too optimistic in the first draft of the report; it was corrected before approval.
