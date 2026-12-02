import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import { attemptDetail, jsonResponse, renderApp, routeFetch, signIn } from "../test/helpers.jsx";

// P7.4 finding U9: after "Submit for grading" the button is replaced by the confirmation group, so keyboard focus
// fell back to <body>. Focus must move into the confirmation, and return to the Submit button when it is cancelled.

beforeEach(() => {
  window.localStorage.clear();
  signIn();
});

function openPage() {
  routeFetch({ "GET /attempts/7": () => jsonResponse(200, attemptDetail()) });
  renderApp("/practice/7");
}

describe("Test screen: focus around the submit confirmation", () => {
  it("moves focus to Keep working when the confirmation appears", async () => {
    const user = userEvent.setup();
    openPage();
    await screen.findByText("Question 1 of 5");

    await user.click(screen.getByRole("button", { name: "Submit for grading" }));

    expect(screen.getByRole("group", { name: "Confirm submission" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Keep working" })).toHaveFocus();
  });

  it("returns focus to Submit for grading after Keep working", async () => {
    const user = userEvent.setup();
    openPage();
    await screen.findByText("Question 1 of 5");
    await user.click(screen.getByRole("button", { name: "Submit for grading" }));

    await user.click(screen.getByRole("button", { name: "Keep working" }));

    expect(screen.getByRole("button", { name: "Submit for grading" })).toHaveFocus();
  });

  // Invariant: focus is not stolen on first render.
  it("does not move focus to the submit area before the person asks to submit", async () => {
    openPage();
    await screen.findByText("Question 1 of 5");

    expect(screen.getByRole("button", { name: "Submit for grading" })).not.toHaveFocus();
    expect(screen.queryByRole("button", { name: "Keep working" })).not.toBeInTheDocument();
  });
});
