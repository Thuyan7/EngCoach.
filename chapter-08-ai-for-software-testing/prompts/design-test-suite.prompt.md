# P8.1 — Design the test suite (EngCoach)

> Note on origin: the original prompt text of this step was not available when this file was written. This file is a reconstruction of the step from the document it produced (`../docs/test-strategy.md`, sections 1 to 13). It is not the owner's original wording. Replace it with the original prompt if the owner still has it.

- Interaction mode: plan-then-approve (no test is written in this step)
- Approval gate: the owner approves the strategy (approved 2026-12-05, five decision points in section 12)
- Canonical output: `chapter-08-ai-for-software-testing/docs/test-strategy.md`

What the step asked for, as recorded in the strategy:

1. State purpose, scope and source precedence (owner decisions, then specification and PRD, then architecture and ADRs, then the review record, then AI suggestions).
2. Describe the system under test and the verified baseline.
3. Build a risk register with likelihood, impact and priority (P0 to P2).
4. Map each risk to the layers that can prove it (unit, API slice, persistence, contract, frontend interaction, one end-to-end scenario) and mark each as covered, partial or gap, from the names and bodies of the existing tests.
5. List the new tests to write, the exact run commands per layer, the evidence rules, and the release gates.
6. State what is deliberately not tested, and the decisions the owner must make.

Constraints that applied: no production code change, no test written, no coverage percentage as a goal, automated tests never call a real external AI service.
