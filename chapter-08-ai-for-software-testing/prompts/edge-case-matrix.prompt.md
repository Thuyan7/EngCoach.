# P8.2 — Find risk-based edge cases (EngCoach)

Source: the owner's prompt, saved as given.

* Role: OPTIONAL (use when the strategy leaves doubt about which edge cases matter most)
* Skills: $brainstorming (required), $test-master (supporting), $systematic-debugging (conditional)
* Interaction mode: plan-then-approve
* Approval gate: I choose which cases to implement

## Inputs

* Approved strategy: ../docs/test-strategy.md
* Feature specification (success/failure/recovery rules): ../../chapter-03-ai-for-requirements-product-analysis/docs/feature-specification.md
* Data model + openapi.yaml: ../../chapter-05-ai-for-software-design-architecture/
* The code paths involved (attach the real code)

## Task

Use $brainstorming to derive a SMALL, ranked set of high-risk cases that the strategy does not yet cover. Consider: duplicate registration, wrong/expired/tampered JWT, accessing another user's attempt, starting a test that does not exist, submitting an attempt twice, submitting after the timer expired, submitting with missing or invalid answers, connection lost mid-test then resume, scoring boundary values (0 correct, all correct, partial), AI explanation service timing out or returning malformed output.

For each case give: ID, setup, action, expected observable result (HTTP status + RFC 9457 body, or UI state), the requirement it protects, and the lowest layer that can prove it. Rank by impact × likelihood and recommend a cut line (top N). Do not write tests yet.

## Constraints and source precedence

1. My newer decisions. 2. Feature spec. 3. Test strategy. 4. AI suggestions.

* Expected results must come from the feature spec or architecture, never invented. If the expected behavior is undefined, mark it "needs decision" instead of guessing.
* Stay inside the approved scope.

## Expected output

A ranked case matrix with a recommended cut line, plus a list of "needs decision" items.

## Save or update

After I approve, append the chosen cases to `../docs/test-strategy.md` (section "Edge-case matrix").

## Human review required

I choose the cut line and resolve every "needs decision" item.

## Validation checklist

* Every case has an expected result traceable to a source document.
* Cases are not duplicates of what the strategy already covers.
* Each case names the layer that proves it.
