# P7.3 — Refactor Accepted Findings (EngCoach)

- Role: PRIMARY
- Skills: $receiving-code-review, $test-master, $verification-before-completion
- Interaction mode: execute-and-verify (one finding per pull request)
- Approval gate: merge only when the owner says "merge"
- Canonical output: code and tests on a branch per finding; the closure
  note added under the finding in
  chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md

## Use this when

The owner has decided the findings from P7.1 (and P7.2 if it ran).
Only findings marked `accepted` are in scope.

## Inputs

- The decisions table in the review record
- The finding's evidence and proposed fix
- Existing tests and CI results
- openapi.yaml and the architecture, when the finding touches them

## Task

For each accepted finding, in the agreed order:

1. Create a branch for that finding.
2. Write a failing test that reproduces the finding, commit it, push it,
   and open a draft pull request.
3. Confirm CI is red for the intended reason.
4. Implement the smallest fix. No drive-by refactors.
5. Push and confirm CI is green.
6. Add a closure note under the finding: CI before, the fix, CI after,
   and the limits of the verification.
7. Update the pull request description and mark it ready.
8. Report to the owner. Merge only after "merge".

If a finding is dead code or documentation only, say that no fail-first
test applies and show the evidence instead (for example, that nothing
references the removed files).

## Scope constraints

- Never weaken or delete an existing test.
- A behavior change must be named and approved by the owner first.
- Do not change the approved API contract silently; if code and
  openapi.yaml differ, report which one is right.
- Keep each diff small enough to review in one sitting.
- Do not claim a result that was not run.

## Expected output

One pull request per finding, each with a red test commit, a fix commit,
a green CI run, and a closure note in the review record.

## Save or update

Record the closure in the review record and set the decision to
"accepted, closed in P7.3".

## Human review required

The owner approves: the order of fixes, every behavior change, any
deferred part of a finding, and every merge.

## Validation checklist

- [ ] The test failed before the fix and passes after it.
- [ ] CI is green on the pull request.
- [ ] The diff contains only what the finding needs.
- [ ] Existing tests are unchanged.
- [ ] The closure note states what was and was not verified.
