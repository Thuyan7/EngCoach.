# P7.1 — Review the Codebase (EngCoach)

- Role: REVIEW GATE
- Skills: $code-review-skill (required), $requesting-code-review
- Interaction mode: inspect-and-report
- Approval gate: the owner accepts or rejects every finding before any refactoring
- Canonical output:
  chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md

## Use this when

Chapter 6 slices are implemented and merged, and the code needs a review
before it is refactored or submitted.

This is a review step only. Do not change code, tests, or documents other
than the review record.

## Inputs

- Backend: chapter-06-ai-coding-pair-programming/taskflow-app/backend/engcoach-backend/
- Frontend: chapter-06-ai-coding-pair-programming/taskflow-app/frontend/
- CI workflow: .github/workflows/engcoach-ci.yml
- Feature specification:
  ../chapter-03-ai-for-requirements-product-analysis/docs/feature-specification.md
- Software architecture and ADRs:
  ../chapter-05-ai-for-software-design-architecture/docs/
- API contract:
  ../chapter-05-ai-for-software-design-architecture/design/openapi.yaml
- Implementation plan:
  ../chapter-06-ai-coding-pair-programming/docs/implementation-plan.md

## Task

Review the code against the approved architecture, API contract, and
feature specification. Cover: error handling, security and configuration
defaults, concurrency, persistence (indexes, constraints), performance
(query counts), contract drift between code and openapi.yaml, and
leftover or dead code.

## Review method

For each finding:

1. Give an ID with a category: `D` defect, `R` risk, `L` limitation,
   `P` preference.
2. Give severity: high, medium, low.
3. Cite evidence as `file:line`.
4. Say how it was verified. Static reading only means the finding is
   labelled "suspected" until it is reproduced.
5. Explain the impact and propose the smallest fix.

A finding without evidence is not a finding. Do not report style
preferences as defects.

## Review priority

When sources conflict, use this precedence:

1. The owner's newer decisions
2. Feature specification and product requirements
3. Software architecture, ADRs, and openapi.yaml
4. The code
5. AI suggestions

If two approved sources conflict, report the contradiction instead of
choosing one silently.

## Scope constraints

- Review the approved MVP only. Check that no code supports Writing,
  Speaking, or other excluded features, and report any adaptive-learning
  behavior as a question for the owner.
- Do not review what you did not read. List what was not reviewed.
- Do not modify code during the review.

## Expected output

A decisions table (ID, severity, category, title, decision, note for the
refactoring step), then findings grouped by category, then:

- Excluded-feature check
- Reviewed (what was actually read)
- Not reviewed (limits of the review)
- Next step and a suggested fix order

Do not provide an overall score.

## Save or update

After the owner decides on every finding, record the decision and date in
the table, then save to
`chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md`.
Open a pull request; do not commit to main.

## Human review required

The owner must explicitly approve: which findings are accepted, which are
rejected or deferred, and any finding that would change product behavior.

## Validation checklist

- [ ] Every finding has `file:line` evidence.
- [ ] Unreproduced findings are labelled "suspected".
- [ ] The "Not reviewed" section lists the real limits.
- [ ] No code was changed during the review.
- [ ] Every finding has a recorded owner decision before P7.3 starts.
