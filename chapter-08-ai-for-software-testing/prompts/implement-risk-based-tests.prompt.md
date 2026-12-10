# P8.3 — Implement risk-based tests (EngCoach)

Source: the owner's prompt, saved as given.

- Role: PRIMARY
- Skills: $test-master (required), $test-driven-development (if installed; otherwise keep the same
  fail-first discipline manually), $systematic-debugging (conditional),
  $verification-before-completion (required), $spring-boot-engineer (backend),
  $react-expert + $typescript-pro (frontend, only if applicable)
- Interaction mode: execute-and-verify (one risk group per session)
- Approval gate: I review the tests and the evidence before they count as done

## Use this when
`test-strategy.md` is approved. Work on ONE risk group (for example "attempt submission")
or one layer in this session.

## Inputs
- Approved strategy + edge-case matrix: ../docs/test-strategy.md
- Feature specification + openapi.yaml
- The code under test and the existing test setup (attach the real files)
- State which risk IDs from the strategy this session covers

## Task
For each selected risk: state what user-observable or API-observable failure the test must
catch, then place the test at the lowest layer that can prove it. Use $test-master for
structure, mocking, and fixtures; keep tests independent and data-isolated.
Write the test first and show it FAIL for the right reason when it targets a known defect,
or PASS for current correct behavior. Assert behavior (status codes, RFC 9457 error bodies,
persisted state, visible UI state), not implementation details or meaningless constants.
Stub the AI explanation service; never call it for real.

If a test exposes a REAL product defect: STOP. Do not change production code. Report it with
evidence and wait for my decision (it re-enters the Chapter 7 workflow: P7.2 → P7.3).
Run the tests and use $verification-before-completion: paste the real commands and outputs.

## Constraints and source precedence
1. My in-session decisions. 2. Test strategy + feature spec. 3. openapi.yaml. 4. AI suggestions.
- Stay within the selected risk IDs; no extra tests "while you are there".
- Never weaken, skip, or delete a test to get a green result.
- No flaky timing: control the clock (inject/fake it) instead of sleeping in tests.
- Do not edit production code in this step.

## Expected output
New tests for the selected risks, real run output, and a list of any defects found.

## Save or update
Commit tests with a message referencing the risk IDs. Update the risk status in
`../docs/test-strategy.md` once I approve (Covered / Defect found / Blocked).

## Human review required
I review that each test would genuinely catch its stated risk, and I decide how to handle any defect found.

## Validation checklist
- Every selected risk ID has at least one test at the stated layer.
- Tests fail or pass for the intended reason (shown, not assumed).
- No real external service is called; no sleeps based on wall-clock time.
- No production code changed.
