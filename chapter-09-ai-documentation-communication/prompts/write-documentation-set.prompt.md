# P9.1 — Write the project documentation set (EngCoach)

Source: the owner's prompt, saved as given.

- Role: PRIMARY
- Skills: $verification-before-completion (required), $spring-boot-engineer + $java-architect (backend facts),
  $openapi-first + $api-designer (API reference), $react-expert + $typescript-pro + $frontend-design
  (frontend facts, only if applicable), $brainstorming (conditional: only to resolve an unclear audience or scope)
- Interaction mode: plan-then-approve (outline first, then drafts)
- Approval gate: I approve the outline, then each document, before saving
- Canonical output: root README.md, backend README, frontend README,
  chapter-09-ai-documentation-communication/docs/user-guide.md,
  chapter-09-ai-documentation-communication/docs/developer-guide.md,
  chapter-09-ai-documentation-communication/docs/project-handover.md

## Use this when
Code, tests, and review are done (Chapters 6-8). Need documentation that lets someone who
was not in the project run, use, and continue it, written from what the repo really does.

## Inputs
- The real repository (attach the actual code, configs, build files, scripts, `.env.example`)
- Requirements + feature spec: ../../chapter-03-ai-for-requirements-product-analysis/docs/
- Design record: ../../chapter-04-ai-for-product-design/docs/product-design.md
- Architecture, ADRs, openapi.yaml: ../../chapter-05-ai-for-software-design-architecture/
- Review record: ../../chapter-07-ai-refactoring-code-review/docs/code-review-and-refactoring.md
- Test strategy + test report: ../../chapter-08-ai-for-software-testing/docs/
- Audiences: (1) a learner using EngCoach, (2) a developer who must run and extend it,
  (3) a successor or teammate taking over the project

## Task
1. Inspect the real repo first. List the facts you will document (how to start the backend,
   database, frontend; ports; environment variables; build and test commands; folder layout).
2. Propose an outline for each document and wait for my approval.
3. Draft, using these rules:
   - README (root + each app): what EngCoach is, the real scope (Reading + Listening, automatic
     scoring with AI explanation), prerequisites, setup, run, test, folder map, links to deeper docs.
   - user-guide: register/login, choose a test or part practice, take a timed test, submit,
     read the result and explanation, view history. Describe only behavior that exists.
   - developer-guide: architecture summary, layering, data model, API reference pointing to
     `openapi.yaml` (do not duplicate it by hand), auth/JWT flow, error format (RFC 9457),
     how to add an endpoint or entity, how to run each test layer, coding conventions in use.
   - project-handover: current status, what is done / partial / not implemented, known
     limitations and deferred review findings, open risks, accepted decisions (link the ADRs),
     what to do next, and how to reproduce the verified state.
4. Use $verification-before-completion: before stating any command, URL, port, variable, or
   result as correct, check it against the repo or run it, and keep the evidence.
   Mark unrun items "Not run", unfinished items "Not implemented", environment gaps "Blocked".

## Constraints and source precedence
1. Real code and configuration in the repo. 2. Observed command output. 3. My decisions.
4. Test report and review record. 5. Older design documents. 6. AI suggestions.
- If documents and code disagree, report the conflict; do not choose the optimistic version.
- Do not describe excluded features (Writing, Speaking, adaptive learning) as available.
- Do not invent screenshots, metrics, deployment URLs, or credentials; never include real secrets.
- Keep each document focused; link instead of copying long content.

## Expected output
An outline for approval, then drafts of the documents above, plus a list of document-vs-code
conflicts found and a list of facts that could not be verified.

## Save or update
After I approve each document, write it to the paths under Canonical output.

## Human review required
I approve the outline and each document, and I confirm that the commands in them work for me.

## Validation checklist
- Every command, path, port, and variable in the docs was checked against the repo.
- No document claims a feature or test result that the repo or the test report does not support.
- Unverified or unfinished items are labeled, not hidden.
- Links between documents resolve.