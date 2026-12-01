import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { attemptDetail, jsonResponse, renderApp, routeFetch, signIn } from "../test/helpers.jsx";

// Finding raised in the review round after R11: the "Submit anyway" button of the unanswered-questions
// confirmation passed the click event as submit's `force` argument, which is always truthy, so it also skipped
// the check that stops a submit while an answer could not be saved.

const Q1 = 101;

beforeEach(() => {
  window.localStorage.clear();
  signIn();
});

afterEach(() => {
  vi.useRealTimers();
});

const submitCalls = (fetchMock) =>
  fetchMock.mock.calls.filter(([url, init]) => url === "/attempts/7/submit" && init?.method === "POST").length;

const submitted = { id: 7, status: "SUBMITTED", score: 3, totalQuestions: 5, answers: [] };

describe("Test screen: Submit anyway", () => {
  it("does not submit while an answer could not be saved, and says so", async () => {
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail()),
      [`PUT /attempts/7/answers/${Q1}`]: () => jsonResponse(500, { title: "Server error" }),
      "POST /attempts/7/submit": () => jsonResponse(200, submitted),
    });
    renderApp("/practice/7");
    const user = userEvent.setup();
    await user.click(await screen.findByRole("radio", { name: /D\. submitted/ }));
    await screen.findByText(/Couldn't save this answer/);

    await user.click(screen.getByRole("button", { name: /Submit for grading/ }));
    await user.click(await screen.findByRole("button", { name: "Submit anyway" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Some answers couldn't be saved yet");
    expect(submitCalls(fetchMock)).toBe(0);
  });

  // Invariant: with every answer saved, Submit anyway still submits the unanswered questions as incorrect.
  it("still submits when nothing failed to save", async () => {
    let done = false;
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail({ status: done ? "SUBMITTED" : "IN_PROGRESS" })),
      "POST /attempts/7/submit": () => {
        done = true;
        return jsonResponse(200, submitted);
      },
    });
    renderApp("/practice/7");
    const user = userEvent.setup();
    await screen.findByText("Question 1 of 5");

    await user.click(screen.getByRole("button", { name: /Submit for grading/ }));
    await user.click(await screen.findByRole("button", { name: "Submit anyway" }));

    expect(await screen.findByText("3 / 5")).toBeInTheDocument();
    expect(submitCalls(fetchMock)).toBe(1);
  });

  // Invariant: the automatic submit when time runs out is meant to go ahead even with an unsaved answer.
  it("the automatic submit at time zero still submits despite an unsaved answer", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail({ type: "MOCK_TEST", part: null, remainingSeconds: 3 })),
      [`PUT /attempts/7/answers/${Q1}`]: () => jsonResponse(500, { title: "Server error" }),
      "POST /attempts/7/submit": () => jsonResponse(200, submitted),
    });
    renderApp("/practice/7");
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    await user.click(await screen.findByRole("radio", { name: /D\. submitted/ }));
    await screen.findByText(/Couldn't save this answer/);

    await vi.advanceTimersByTimeAsync(5000);

    expect(submitCalls(fetchMock)).toBeGreaterThanOrEqual(1);
  });
});
