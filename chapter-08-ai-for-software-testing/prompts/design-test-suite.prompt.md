# P8.1 — Design the test suite (EngCoach)

Source: the owner's prompt, saved as given.

* Role: PRIMARY
* Skills: $brainstorming (required), $test-master (required), $verification-before-completion (supporting), $spring-boot-engineer (backend), $sql-pro (if DB behavior is tested), $react-expert + $typescript-pro (frontend, only if React/TypeScript)
* Interaction mode: plan-then-approve
* Approval gate: approve the strategy before it is saved or any test is written
* Canonical output: chapter-08-ai-for-software-testing/docs/test-strategy.md

## Use this when

Chapter 7 review is finished: accepted findings are fixed or explicitly deferred, and the code is stable enough to test. Need a risk-based plan for what to test, where, and how to prove it, before writing tests.

## Inputs

* Product requirements + feature specification: ../../chapter-03-ai-for-requirements-product-analysis/docs/
* Architecture, ADRs, openapi.yaml: ../../chapter-05-ai-for-software-design-architecture/
* Review record (accepted risks, deferrals): ../../chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md
* The current codebase (attach the real modules)
* Environment facts: how to start backend, database, and frontend locally; what is available for free (e.g. Docker or not)

If the environment facts are missing, ask me. Do not assume Docker or a browser is available.

## Task

Use $brainstorming to rank risks by user impact × likelihood, using the real journeys: register/login, per-user data isolation, timed test (start, timer, auto-submit on expiry), submit, automatic scoring, AI-generated explanation, result, history. Examples of high-impact risks: a wrong score, one user reading another user's attempt, an attempt lost on expiry, a double submit, an expired JWT mid-test.

Use $test-master to map each priority risk to the LOWEST test layer that can prove it: unit (scoring logic, timer rules), slice/API tests (controllers, security, RFC 9457 errors), persistence tests (repositories, constraints), contract checks against `openapi.yaml`, frontend interaction tests, and a minimal E2E for the main journey only.

Define: fixtures and test data isolation, how the AI explanation service is replaced by a stub (test the contract and failure handling, never the exact generated text), commands to run each layer, evidence to record, and release gates (what must pass before delivery). Every claim in the plan must have a concrete verification command ($verification-before-completion). List what is explicitly NOT tested and why.

## Constraints and source precedence

1. My newer decisions. 2. Feature spec + PRD. 3. Architecture + openapi.yaml. 4. Review record. 5. AI suggestions.

* Only the approved MVP scope (Reading + Listening). No tests for Writing, Speaking, adaptive learning.
* Prefer fewer, meaningful tests over coverage numbers; do not target a coverage percentage as a goal.
* Do not call real external AI services in automated tests.
* Do not change production code in this step.

## Expected output

A draft `test-strategy.md`: ranked risk list, risk→layer map, fixtures/isolation, commands, evidence format, release gates, and an explicit "not tested" list.

## Save or update

After I approve, write to `chapter-08-ai-for-software-testing/docs/test-strategy.md`.

## Human review required

I approve the risk ranking, the layer choices, the release gates, and the "not tested" list.

## Validation checklist

* Every P0 feature and every high-impact risk maps to at least one test layer.
* Each release gate has a runnable command.
* AI-dependent behavior is tested through a stub, with failure handling covered.
* Nothing outside the approved scope is planned.
