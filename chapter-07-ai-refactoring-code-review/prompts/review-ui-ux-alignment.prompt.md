# P7.4 — Review UI/UX Alignment with the Approved Design (EngCoach)

- Role: REVIEW GATE
- Skills: $design-auditor (required), $web-design-guidelines (required),
  $frontend-design, $verification-before-completion
- Interaction mode: inspect-and-report, then fix only approved findings
- Approval gate: the owner accepts findings before any fix, and confirms
  the final UI against the approved design
- Canonical output:
  chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md
  (section "P7.4"), with screenshots under
  chapter-07-ai-refactoring-code-review/evidence/

## Use this when

The frontend works with the backend and the approved design exists.
Need to check that the running UI matches the approved design before the
project is submitted.

## Inputs

- Design decision record:
  ../chapter-04-ai-for-product-design/docs/product-design.md
- Design brief:
  ../chapter-04-ai-for-product-design/docs/product-design-brief.md
- Feature specification:
  ../chapter-03-ai-for-requirements-product-analysis/docs/feature-specification.md
- Reviewed prototype:
  ../chapter-04-ai-for-product-design/prototype/index.html
- The running frontend (`npm run dev`)

## Task

Run the app and inspect each screen in each required state: default,
loading, empty, error, success, and the timer states (normal, warning,
danger). Check at desktop width and at 375 px. Check keyboard use,
focus visibility, contrast, touch targets, reduced motion, and dark mode.
Use real screenshots and measured values, not impressions.

## Review method

For each finding:

1. ID `U<n>`, severity, and release impact: "blocks release" or
   "can defer".
2. Evidence: a screenshot path and a measured value (for example a
   contrast ratio or a computed style).
3. The approved source it deviates from.
4. The smallest correction.

A finding without evidence is not a finding.

## Review priority

When sources conflict, use this precedence:

1. The owner's newer decisions
2. Product design decision record
3. Design brief
4. AI suggestions

If the UI contradicts an older approved document because the owner later
chose differently, record the contradiction and let the owner decide; do
not pick silently.

## Scope constraints

- Review alignment with the approved design only. Do not redesign.
- State the limits of the evidence (for example, that the backend was
  mocked and only frontend states were checked).
- Fix only accepted findings, one pull request each, using the P7.3
  workflow: failing test, CI red, fix, CI green, before and after
  screenshots.
- Any behavior change must be named and approved first.

## Expected output

A findings table, one bullet per finding with evidence paths, a matrix
of the states that were exercised, what already matches the approved
design, the limits, and the next step.

## Save or update

After the owner decides, record each decision and, for fixed findings,
the closure with before and after evidence. If the owner changes a design
decision, update the decision record and the brief in separate pull
requests, keeping the original text visible. Finish with an outcome
section listing what was fixed, rejected, deferred, and not covered.

## Human review required

The owner approves: which findings are fixed, any change of design
direction (for example keeping the green palette instead of the approved
blue), every behavior change, and the final UI against the design.

## Validation checklist

- [ ] Every finding has a screenshot and a measured value.
- [ ] Each fix has a test that failed first.
- [ ] Before and after screenshots exist for each fixed finding.
- [ ] Deferred and uncovered states are listed.
- [ ] The owner confirmed the final UI against the approved design.
