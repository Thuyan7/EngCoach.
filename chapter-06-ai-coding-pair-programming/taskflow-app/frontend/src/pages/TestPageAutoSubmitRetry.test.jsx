import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { attemptDetail, jsonResponse, renderApp, routeFetch, signIn } from "../test/helpers.jsx";

// P7.3 / finding R11: when the automatic submit at time zero fails (network error), the learner must not be
// left with an expired test that never submits. The automatic submit retries every 5 seconds, at most 5 times.

beforeEach(() => {
  window.localStorage.clear();
  signIn();
  vi.useFakeTimers({ shouldAdvanceTime: true });
});

afterEach(() => {
  vi.useRealTimers();
});

const submitCalls = (fetchMock) =>
  fetchMock.mock.calls.filter(([url, init]) => url === "/attempts/7/submit" && init?.method === "POST").length;

const submitted = { id: 7, status: "SUBMITTED", score: 3, totalQuestions: 5, answers: [] };

describe("Test screen: auto-submit at time zero fails", () => {
  it("retries automatically and shows the result once a retry succeeds", async () => {
    let failures = 1;
    let done = false;
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail({
        type: "MOCK_TEST", part: null, remainingSeconds: 0, status: done ? "SUBMITTED" : "IN_PROGRESS",
      })),
      "POST /attempts/7/submit": () => {
        if (failures > 0) {
          failures -= 1;
          return new Error("network down");
        }
        done = true;
        return jsonResponse(200, submitted);
      },
    });
    renderApp("/practice/7");
    await screen.findByRole("alert");

    await vi.advanceTimersByTimeAsync(5000);

    expect(await screen.findByText("3 / 5")).toBeInTheDocument();
    expect(submitCalls(fetchMock)).toBe(2);
  });

  it("gives up after 5 retries and keeps the error message and the manual button", async () => {
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail({ type: "MOCK_TEST", part: null, remainingSeconds: 0 })),
      "POST /attempts/7/submit": () => new Error("network down"),
    });
    renderApp("/practice/7");
    await screen.findByRole("alert");

    await vi.advanceTimersByTimeAsync(60000);

    expect(submitCalls(fetchMock)).toBe(6); // the first automatic submit plus 5 retries
    expect(screen.getByRole("alert")).toHaveTextContent("We couldn't grade your attempt");
    expect(screen.getByRole("button", { name: /Submit for grading/ })).toBeEnabled();
  });

  // Invariant: the manual button still works after the automatic attempts.
  it("the manual Submit button still submits after a failed automatic submit", async () => {
    let fail = true;
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail({
        type: "MOCK_TEST", part: null, remainingSeconds: 0, status: fail ? "IN_PROGRESS" : "SUBMITTED",
      })),
      "POST /attempts/7/submit": () => (fail ? new Error("network down") : jsonResponse(200, submitted)),
    });
    renderApp("/practice/7");
    await screen.findByRole("alert");
    await vi.advanceTimersByTimeAsync(60000); // let the automatic retries run out
    const callsBefore = submitCalls(fetchMock);

    fail = false;
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    await user.click(screen.getByRole("button", { name: /Submit for grading/ }));
    await user.click(await screen.findByRole("button", { name: "Submit anyway" }));

    expect(await screen.findByText("3 / 5")).toBeInTheDocument();
    expect(submitCalls(fetchMock)).toBe(callsBefore + 1);
  });

  // Invariant: only the automatic submit at time zero retries; a manual submit that fails is not repeated.
  it("does not retry a manual submit that fails while time is left", async () => {
    const fetchMock = routeFetch({
      "GET /attempts/7": () => jsonResponse(200, attemptDetail({ type: "MOCK_TEST", part: null, remainingSeconds: 3000 })),
      "POST /attempts/7/submit": () => new Error("network down"),
    });
    renderApp("/practice/7");
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    await user.click(await screen.findByRole("button", { name: /Submit for grading/ }));
    await user.click(await screen.findByRole("button", { name: "Submit anyway" }));
    await screen.findByRole("alert");

    await vi.advanceTimersByTimeAsync(60000);

    expect(submitCalls(fetchMock)).toBe(1);
  });
});
