import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import { AUTH_OK, attemptDetail, jsonResponse, questionsFixture, renderApp, routeFetch, signIn } from "../test/helpers.jsx";

// P8.3, N3 (risk K2: the token expires in the middle of a test).
// Expected result: README and feature specification section 5: when the token expires, the next request returns 401,
// the learner is signed out and logs in again, and the attempt resumes with the answers already saved.
// The server is a small stateful fake: it keeps the saved answers, answers 401 to any request that carries a token
// other than the one it currently accepts, and accepts the new token once the learner logs in again.

const ATTEMPT = 88;
const OLD_TOKEN = "jwt-abc"; // what signIn() stores
const NEW_TOKEN = AUTH_OK.accessToken;
const [q1, q2] = questionsFixture().slice(0, 2); // ids 101 and 102

beforeEach(() => window.localStorage.clear());

function fakeServer() {
  const state = { accepted: OLD_TOKEN, saved: {}, submitted: false, tokensSeenOnAttemptReads: [] };
  const guarded = (handler) => (init) =>
    init.headers?.Authorization === `Bearer ${state.accepted}`
      ? handler(init)
      : jsonResponse(401, { type: "about:blank", title: "Authentication required", status: 401 });
  const savePut = (questionId) =>
    guarded((init) => {
      state.saved[questionId] = JSON.parse(init.body).chosenOption;
      return jsonResponse(200, { questionId, chosenOption: state.saved[questionId] });
    });

  const routes = {
    "POST /auth/login": () => {
      state.accepted = NEW_TOKEN;
      return jsonResponse(200, AUTH_OK);
    },
    "GET /parts": guarded(() => jsonResponse(200, ["Part 5"])),
    "GET /attempts": guarded(() => jsonResponse(200, [])),
    "GET /tests": guarded(() =>
      jsonResponse(200, [{ id: 21, title: "Resume Test", description: "d", parts: [{ part: "Part 5", questionCount: 2, durationSeconds: 600 }] }]),
    ),
    "POST /attempts": guarded(() => jsonResponse(201, { id: ATTEMPT, type: "TEST" })), // resume: same attempt id
    [`GET /attempts/${ATTEMPT}`]: (init) => {
      state.tokensSeenOnAttemptReads.push(init.headers?.Authorization);
      return guarded(() =>
        jsonResponse(200, attemptDetail({
          id: ATTEMPT, type: "TEST", testId: 21, selectedParts: ["Part 5"], part: undefined,
          status: state.submitted ? "SUBMITTED" : "IN_PROGRESS", remainingSeconds: 500,
          answers: Object.entries(state.saved).map(([questionId, chosenOption]) => ({ questionId: Number(questionId), chosenOption })),
          questions: [q1, q2],
        })),
      )(init);
    },
    [`PUT /attempts/${ATTEMPT}/answers/${q1.id}`]: savePut(q1.id),
    [`PUT /attempts/${ATTEMPT}/answers/${q2.id}`]: savePut(q2.id),
    [`POST /attempts/${ATTEMPT}/submit`]: guarded(() => {
      state.submitted = true;
      return jsonResponse(200, { id: ATTEMPT, status: "SUBMITTED", score: 0, totalQuestions: 2, answers: [] });
    }),
  };
  return { state, routes, expire: () => { state.accepted = null; } };
}

async function logInAgain(user) {
  await user.type(screen.getByLabelText("Email"), "learner@example.com");
  await user.type(screen.getByLabelText("Password"), "correct-horse-battery");
  await user.click(screen.getByRole("button", { name: "Log in" }));
  expect(await screen.findByRole("heading", { name: /Make every practice/ })).toBeInTheDocument();
}

async function backToTheSameAttempt(user) {
  await user.click(screen.getByRole("link", { name: "Practice Tests" }));
  await user.click(await screen.findByRole("button", { name: /Start full test/ }));
}

describe("401 in the middle of a test (K2)", () => {
  it("a 401 while saving an answer sends the learner to Login; after logging in again the attempt resumes with the saved answer", async () => {
    const user = userEvent.setup();
    const server = fakeServer();
    routeFetch(server.routes);
    signIn();
    renderApp(`/practice/${ATTEMPT}`);

    await screen.findByText(q1.prompt);
    await user.click(screen.getByRole("radio", { name: /B\. to submit/ }));
    expect(await screen.findByText("Saved")).toBeInTheDocument();

    server.expire(); // the token runs out here
    await user.click(screen.getByRole("button", { name: "Next" }));
    await user.click(screen.getByRole("radio", { name: /A\. near/ }));

    expect(await screen.findByRole("heading", { name: "Log in" })).toBeInTheDocument();
    expect(window.localStorage.getItem("engcoach.session")).toBeNull();

    await logInAgain(user);
    await backToTheSameAttempt(user);

    // Resumes at the first question without a saved answer, and the saved one is still there.
    expect(await screen.findByText(q2.prompt)).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Previous" }));
    expect(screen.getByRole("radio", { name: /B\. to submit/ })).toBeChecked();
    expect(server.state.saved).toEqual({ [q1.id]: "to submit" }); // the answer typed after expiry was never stored
    expect(server.state.tokensSeenOnAttemptReads.at(-1)).toBe(`Bearer ${NEW_TOKEN}`);
  });

  it("a 401 on Submit sends the learner to Login; after logging in again both saved answers are there and Submit works", async () => {
    const user = userEvent.setup();
    const server = fakeServer();
    routeFetch(server.routes);
    signIn();
    renderApp(`/practice/${ATTEMPT}`);

    await screen.findByText(q1.prompt);
    await user.click(screen.getByRole("radio", { name: /B\. to submit/ }));
    await screen.findByText("Saved");
    await user.click(screen.getByRole("button", { name: "Next" }));
    await user.click(screen.getByRole("radio", { name: /A\. near/ }));
    await screen.findByText("Saved");

    server.expire();
    await user.click(screen.getByRole("button", { name: "Submit for grading" }));

    expect(await screen.findByRole("heading", { name: "Log in" })).toBeInTheDocument();
    expect(server.state.submitted).toBe(false);

    await logInAgain(user);
    await backToTheSameAttempt(user);

    expect(await screen.findByRole("button", { name: "Submit for grading" })).toBeInTheDocument();
    expect(server.state.saved).toEqual({ [q1.id]: "to submit", [q2.id]: "near" });
    await user.click(screen.getByRole("button", { name: "Submit for grading" }));
    expect(await screen.findByRole("heading", { name: "TOEIC Test result" })).toBeInTheDocument();
    expect(server.state.submitted).toBe(true);
  });
});
