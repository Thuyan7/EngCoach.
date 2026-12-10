# P8.2 — Edge-case matrix (EngCoach)

> Note on origin: the original prompt text of this step was not available when this file was written. This file is a reconstruction of the step from the document it produced (`../docs/test-strategy.md`, section 14). It is not the owner's original wording. Replace it with the original prompt if the owner still has it.

- Interaction mode: plan-then-approve (no test is written in this step)
- Approval gate: the owner approves the matrix and the cut line (approved 2026-12-05)
- Canonical output: section 14 of `chapter-08-ai-for-software-testing/docs/test-strategy.md`

What the step asked for, as recorded in the strategy:

1. For each feature area, list edge cases (boundaries, empty and oversized input, timing, concurrency, case and encoding, failure of an outside service).
2. Say for each case what the specification says, what the code does today, and whether a test exists.
3. Separate the cases that need an owner decision (the "Needs decision" table, decisions ND1 to ND6) from those that do not.
4. Propose a cut line: the few edge cases worth a test now (E1, E2, E14, E5, E6) and the ones left out, with reasons.

Constraint: a behaviour that is not defined in the specification is raised as a question, not decided by the AI.
