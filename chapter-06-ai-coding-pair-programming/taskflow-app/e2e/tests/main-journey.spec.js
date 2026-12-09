import { test, expect } from "@playwright/test";

// P8.3, N9 (risk K7: each layer passes alone but the real app fails end to end).
//
// One learner goes through the main journey on the real frontend and the real backend: register, log out, log in,
// start Part 5 practice, answer two questions, submit, read the result, and find the attempt in the history.
//
// The backend has no Anthropic key, so the explanation of a wrong answer is UNAVAILABLE and the result page must
// say so. Data: the backend started with the sample question bank, whose first two Part 5 questions are fixed:
//   1. "All expense reports must be submitted _____ Friday ..."  options on / by / with / during, correct: by
//   2. "Ms. Huang is responsible _____ training ..."              options of / with / for / to,   correct: for
// Part practice lists the questions of the Part by ascending id, so these come first. The learner answers 1 wrongly
// ("on") and 2 rightly ("for"), and leaves the other 28 unanswered: expected score 1 of 30.

const PASSWORD = "e2e-correct-horse-battery";

test("a learner registers, logs in, practises Part 5, sees the result and finds it in the history", async ({ page }) => {
  const email = `e2e-${Date.now()}@example.com`;

  // Register: the account is created and the learner lands on the dashboard.
  await page.goto("/register");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByRole("button", { name: "Create account" }).click();
  await expect(page.getByRole("heading", { name: /Make every practice/ })).toBeVisible();

  // Log out, then log in with the same credentials.
  await page.getByRole("button", { name: "Log out" }).click();
  await expect(page.getByRole("heading", { name: "Log in" })).toBeVisible();
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password").fill(PASSWORD);
  await page.getByRole("button", { name: "Log in" }).click();
  await expect(page.getByRole("heading", { name: /Make every practice/ })).toBeVisible();

  // Start Part 5 practice from the dashboard.
  await page.locator("button.jump-part", { hasText: "Part 5" }).click();
  await expect(page.getByText("Question 1 of 30")).toBeVisible();

  // Question 1: answer wrongly. Question 2: answer rightly. Each answer is saved by the server.
  await expect(page.getByText("All expense reports must be submitted")).toBeVisible();
  await page.getByRole("radio", { name: /A\. on/ }).check();
  await expect(page.getByText("Saved")).toBeVisible();
  await page.getByRole("button", { name: "Next" }).click();
  await expect(page.getByText("Ms. Huang is responsible")).toBeVisible();
  await page.getByRole("radio", { name: /C\. for/ }).check();
  await expect(page.getByText("Saved")).toBeVisible();

  // Submit with 28 questions unanswered: the learner confirms.
  await page.getByRole("button", { name: "Submit for grading" }).click();
  await page.getByRole("button", { name: "Submit anyway" }).click();

  // Result: 1 of 30, question 1 incorrect with the explanation shown as unavailable, question 2 correct.
  await expect(page.getByRole("heading", { name: "Part 5 result" })).toBeVisible();
  await expect(page.getByText("1 / 30")).toBeVisible();
  await expect(page.getByText("Question 1 — Incorrect")).toBeVisible();
  await expect(page.getByText("Question 2 — Correct")).toBeVisible();
  await expect(page.getByText("The explanation for this question is unavailable right now.")).toBeVisible();

  // History: the attempt is listed with its name and score.
  await page.getByRole("link", { name: "My Progress" }).click();
  await expect(page.getByRole("heading", { name: "Attempt history" })).toBeVisible();
  const row = page.locator("li.history-row").first();
  await expect(row).toContainText("Part 5");
  await expect(row).toContainText("1 / 30");
});
