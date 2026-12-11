# P9.2 — Review the project handover (EngCoach)

Source: the owner's prompt, saved as given.

* Role: REVIEW GATE
* Skills: $verification-before-completion (required), $code-review-excellence (supporting), $spring-boot-engineer (backend checks), $react-expert (frontend checks, only if applicable)
* Interaction mode: inspect-and-report
* Approval gate: I accept/reject/defer each finding before any document changes

## Use this when

The documentation set from P9.1 exists. Need to prove that a "clean reader" can follow it without hidden knowledge.

## Inputs

* All documents from P9.1 (README files, user-guide, developer-guide, project-handover)
* The real repository and a clean working environment (a fresh clone, no existing local state, if possible)
* Test report: ../../chapter-08-ai-for-software-testing/docs/test-report.md

## Task

Act as a reader who knows nothing about the project. Follow the README literally, step by step: clone, configure the environment, start the database, backend, and frontend, open the app, run the main user journey, and run the documented tests. Use $verification-before-completion to check every command, path, port, variable name, URL, and link against the real repo. Also check: terminology is consistent (user / test / question / attempt / part / score), the handover's "done / partial / not implemented" statements match the code and the test report, and no document promises an excluded feature.

Report findings first. For each: ID, document + section, what was followed, what actually happened (evidence), whether it BLOCKS a clean reader or is a non-blocking improvement, and the smallest correction. Do not edit any document in this step.

## Constraints and source precedence

1. What actually happens when following the docs. 2. Real code and configuration. 3. Test report.
2. My decisions. 5. AI suggestions.

* Do not rely on knowledge from earlier chats; use only the repo and the documents.
* Do not fix by guessing: if a step cannot be completed, report where and why it stopped.
* Keep blockers separate from nice-to-have edits.

## Expected output

A findings list split into "Blockers" and "Improvements", with evidence for each, and a one-line verdict on whether a clean reader could reach a running app and a completed test using the docs alone.

## Save or update

After I accept findings, apply only those corrections to the affected documents and re-run the failing steps to confirm the fix.

## Human review required

I accept, reject, or defer each finding, and I confirm the corrected steps work on my own machine.

## Validation checklist

* Every blocker has a reproducible step and evidence.
* Re-running the corrected steps shows they now work (or states what still fails).
* No unaccepted change was applied.
