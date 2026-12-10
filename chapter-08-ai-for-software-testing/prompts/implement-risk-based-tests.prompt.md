# P8.3 — Implement risk-based tests (EngCoach)

> Note on origin: the original prompt text of this step was not available when this file was written. This file is a reconstruction of the step from the repository history and `../docs/test-strategy.md` section 15 and the `../evidence/p8.3-*.md` files. It is not the owner's original wording. Replace it with the original prompt if the owner still has it.

- Interaction mode: execute-and-verify, one risk group per session, one pull request per group
- Approval gate: the owner says "merge"; a defect found by a test is reported and the owner decides the fix
- Canonical output: tests under `chapter-06-ai-coding-pair-programming/taskflow-app/` (backend, frontend, `e2e/`), CI jobs in `.github/workflows/engcoach-ci.yml`, status table in section 15 of the strategy, and one evidence file per group in `../evidence/`

How the step was carried out:

1. Implement the planned tests (N1 to N9, E1, E2, E5, E6, E14) in risk order, each group on its own branch and pull request.
2. Run the tests; read the real result lines from the CI job logs, not from a summary.
3. Never call a real AI service; use a local fake server.
4. When a test shows unexpected behaviour (E6: passwords over 72 bytes silently cut by BCrypt), stop, report, and wait for the owner's decision before changing production code.
5. After each merge, update the status table and add the evidence file.

Result: all fourteen planned tests are Covered; one defect found and fixed (E6); CI gained a MySQL job and an end-to-end job.
