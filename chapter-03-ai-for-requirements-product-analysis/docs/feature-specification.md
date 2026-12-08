# EngCoach — Feature Specification

**Status:** Approved
**Source:** product-requirements.md (Approved), project-context.md

## 1. Registration
Success: submit email+password → account created → auto-login → dashboard.
Failure: email already registered; invalid format/short password → inline validation.
Resolved 2026-12-08 (ND3): a password longer than 72 bytes in UTF-8 is also rejected with inline validation (422), because the hashing algorithm ignores everything past 72 bytes. The same limit applies to the new password in section 3. Login does not apply it, so an account created before this rule can still log in.
Recovery: correct field and resubmit without losing other fields.
Persistence: account stored on success; password stored hashed.
Authorization: public action, no auth required.

## 2. Login
Success: correct credentials → session created → dashboard.
Failure: wrong email/password → generic error, no field disclosure.
Recovery: retry immediately, no lockout in MVP.
Persistence: session persists until logout/expiration.
Authorization: post-login actions scoped to that user only.

## 3. Password Reset
Success: request reset → email link → new password set → old password invalid.
Failure: unregistered email → same generic confirmation message; expired/used link → clear error.
Recovery: can request a new link anytime.
Persistence: tokens single-use, time-limited.
Authorization: only valid token holder can set new password.

## 4. Browse & Start Part Practice
Success: browse by Part → select → start, no mandatory timer.
Failure: empty exercise content → friendly "not available yet" message.
Recovery: go back and pick a different Part.
Persistence: N/A until answering starts.
Authorization: requires login; content not user-specific.

## 5. Start & Take Full Mock Test
Success: start → visible countdown → answer → submit or timer expires.
Failure: starting new test while one in progress → resumes existing one.
Recovery: closing/reopening restores exact progress and remaining time; timer keeps running against real elapsed time.
Persistence: each answer auto-saved as user progresses.
Authorization: only the attempt owner can resume/submit it.
Timeout behavior (decision recorded 2026-12-05, PRD OQ-003): the server computes the remaining time; at zero the app submits automatically (retried up to 5 times on failure); after the deadline the server rejects answer saves (409) but still accepts a submit and grades the answers already saved; starting the same timed attempt again after the deadline grades the old attempt and opens a fresh one. Part practice is untimed.

## 6. Submit & Grading
Success: submit → auto-score → unanswered = incorrect → score + explanations within 5s.
Failure: AI explanation generation fails for some items → score still shown; affected items show retry message. Double-submission treated as single attempt.
Recovery: retrying re-requests explanation without re-scoring.
Persistence: submitted attempt saved permanently as a completed record.
Authorization: only owner can submit/view graded result.
Score representation (decision recorded 2026-12-05, PRD OQ-004): correct out of total and per-Part accuracy; an estimated Listening and Reading score each on a 5 to 495 scale rounded to a multiple of 5, available only when the attempt contains every Part of that section; an estimated total only when both sections have an estimate. These are estimates, not official ETS scores.

## 7. View Progress History & Chart
Success: view list of attempts + score trend chart.
Failure: no attempts yet → empty state message.
Recovery: N/A (read-only).
Persistence: reflects all completed attempts in real time.
Authorization: user sees only their own history/chart.

## 8. Delete an Attempt
Success: select attempt → confirm → removed from history and chart immediately.
Failure: attempting to delete another user's attempt → authorization error, no effect.
Recovery: none — deletion is permanent (explicit assumption).
Persistence: deleted attempts removed from storage permanently.
Authorization: only the attempt's owner can delete it.