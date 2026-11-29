import { request } from "./client.js";

// POST /attempts -> 201 {id,type,part,status,startedAt}. Resume semantics:
// an existing IN_PROGRESS attempt for the same Part is returned.
export function startPartPractice(token, part) {
  return request("/attempts", { method: "POST", token, body: { type: "PART_PRACTICE", part } });
}

// Practice built from the learner's current mistakes; `part` is optional. Resumes an unfinished one.
export function startMistakePractice(token, part) {
  return request("/attempts", { method: "POST", token, body: part ? { type: "MISTAKE_PRACTICE", part } : { type: "MISTAKE_PRACTICE" } });
}

export function getAttempt(token, attemptId) {
  return request(`/attempts/${attemptId}`, { token });
}

export function saveAnswer(token, attemptId, questionId, chosenOption) {
  return request(`/attempts/${attemptId}/answers/${questionId}`, {
    method: "PUT", token, body: { chosenOption },
  });
}

export function listAttempts(token) {
  return request("/attempts", { token });
}

export function deleteAttempt(token, attemptId) {
  return request(`/attempts/${attemptId}`, { method: "DELETE", token });
}

export function submitAttempt(token, attemptId) {
  return request(`/attempts/${attemptId}/submit`, { method: "POST", token });
}

export function getAttemptResult(token, attemptId) {
  return request(`/attempts/${attemptId}/result`, { token });
}

export function retryExplanation(token, attemptId, questionId) {
  return request(`/attempts/${attemptId}/answers/${questionId}/retry-explanation`, { method: "POST", token });
}

export function startMockTest(token) {
  return request("/attempts", { method: "POST", token, body: { type: "MOCK_TEST" } });
}

// POST /attempts -> TEST attempt scoped to one Test and selected Parts.
export function startToeicTest(token, testId, parts) {
  return request("/attempts", { method: "POST", token, body: { type: "TEST", testId, parts } });
}

// Estimated TOEIC score and per-Part accuracy of one submitted attempt.
export function getAttemptScore(token, attemptId) {
  return request(`/attempts/${attemptId}/score`, { token });
}

// Accuracy by Part across all submitted attempts, plus the latest estimate.
export function getPartStats(token) {
  return request("/attempts/part-stats", { token });
}

// Questions the learner got wrong the last time they answered them; optional Part filter.
export function getMistakes(token, part) {
  const query = part ? `?part=${encodeURIComponent(part)}` : "";
  return request(`/attempts/mistakes${query}`, { token });
}

// The learner's time zone decides which calendar day an answer belongs to.
function timeZoneQuery() {
  try {
    const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
    return zone ? `?timeZone=${encodeURIComponent(zone)}` : "";
  } catch (error) {
    return "";
  }
}

// Study streak and the study days of one month (yyyy-MM; omit for the current month).
export function getStreak(token, month) {
  const zone = timeZoneQuery();
  const monthPart = month ? `${zone ? "&" : "?"}month=${encodeURIComponent(month)}` : "";
  return request(`/streak${zone}${monthPart}`, { token });
}
