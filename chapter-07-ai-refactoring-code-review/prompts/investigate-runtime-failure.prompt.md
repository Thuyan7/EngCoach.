# P7.2 — Investigate a Runtime Failure (EngCoach)

- Role: SUPPORTING (conditional step)
- Skills: $systematic-debugging (required)
- Interaction mode: reproduce-then-diagnose
- Approval gate: the owner approves the diagnosis before any fix is planned
- Canonical output: a diagnosis section under the related finding in
  chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md

## Use this when

There is a reproducible runtime failure or an explicit evidence gap:
a wrong score, a 401 or 403 at the wrong time, a timer or submit race,
data that is not persisted, or a screen that gets stuck.

Do not use this step when there is no failure and no reproduction steps.
Record "not executed (no trigger)" with the date and the reason instead.
Never assume a cause from a symptom.

## Inputs

- The owner's report: what was done, what was expected, what happened
- Logs, stack traces, screenshots, or request/response bodies
- The related findings in the review record
- The code paths involved

## Task

1. Restate the symptom in one sentence and confirm it with the owner.
2. Reproduce it. Write down the exact steps, data, and environment.
   If it cannot be reproduced, say so and stop.
3. Form hypotheses and test them one at a time, with evidence for each.
4. State the root cause only when a test or observation confirms it.
5. Propose the smallest fix. Do not implement it in this step.

## Scope constraints

- Do not fix while diagnosing.
- Do not widen the investigation to unrelated code.
- Label anything not confirmed as "suspected".

## Expected output

Symptom, reproduction steps, evidence, confirmed root cause (or
"not confirmed"), related finding IDs, and the smallest proposed fix.

## Save or update

Add the diagnosis under the related finding after the owner approves it.
If the step did not run, write the "not executed" note in the record.

## Human review required

The owner approves the diagnosis and decides whether it becomes an
accepted finding for P7.3.

## Validation checklist

- [ ] The failure was reproduced, or the record says it was not.
- [ ] The root cause is backed by evidence, not by a guess.
- [ ] No code was changed during the investigation.
