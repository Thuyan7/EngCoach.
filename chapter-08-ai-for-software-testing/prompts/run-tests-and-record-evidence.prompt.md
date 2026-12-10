# P8.4 — Run tests and record evidence (EngCoach)

Source: the owner's prompt, saved as given.

* Role: PRIMARY
* Skills: $verification-before-completion (required), $systematic-debugging (if IF-BLOCKED failures appear), $requesting-code-review (supporting, before declaring the test package done)
* Interaction mode: execute-and-verify
* Approval gate: I approve the report; evidence controls status, not the AI's summary
* Canonical output: chapter-08-ai-for-software-testing/docs/test-report.md

## Use this when

Risk-based tests (P8.3) are written. Need an honest, reproducible record of what passed, failed, or could not be run.

## Inputs

* Approved strategy and release gates: ../docs/test-strategy.md
* The test suite and the exact run commands from the strategy
* The local environment (state what is and is not available: database, Docker, browser)

## Task

Use $verification-before-completion. Run every command listed in the strategy, layer by layer. For each command record: the exact command, the date/time, the observed result (counts and any failure messages), and a status of Passed / Failed / Blocked / Not run. Never infer a pass; never reuse an old or partial run as fresh evidence. If something cannot run (missing Docker, browser, database), state the concrete reason and the exact command to run once the environment is ready — do not mark it Passed. Then evaluate each release gate from the strategy: Met / Not met / Not verified, with the evidence line that justifies it. List open defects with their severity and the finding or risk ID they relate to.

## Constraints and source precedence

1. Observed command output. 2. Test strategy. 3. My decisions. 4. AI suggestions.

* Do not fix failures in this step; report them. Do not edit tests to turn red into green.
* Do not summarize optimistically: a partially run suite is "partial", not "passed".
* Keep raw output excerpts, not only your conclusion.

## Expected output

A `test-report.md` with: environment, per-command results, release-gate table, open defects, "Blocked / Not run" items with next steps, and an honest overall status.

## Save or update

After I approve, write to `chapter-08-ai-for-software-testing/docs/test-report.md`.

## Human review required

I confirm the report matches what I saw when running the commands myself, and I decide whether open defects block delivery or are accepted limitations.

## Validation checklist

* Every status is backed by a command and output from this session.
* Blocked / Not run items include a reason and a next command.
* Release gates are evaluated individually, not rolled into one verdict.
* No test or production code was changed to improve the result.
