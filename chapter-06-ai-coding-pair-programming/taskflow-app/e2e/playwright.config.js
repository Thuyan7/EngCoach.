import { defineConfig, devices } from "@playwright/test";

// P8.3 N9. The backend (:8080) and the frontend dev server (:5173) are started before this runs (by the CI job,
// or by hand, see README.md). Chromium only, one worker, no retries: a flaky scenario should be fixed, not repeated.
export default defineConfig({
  testDir: "./tests",
  timeout: 60_000,
  expect: { timeout: 15_000 },
  workers: 1,
  retries: 0,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: process.env.E2E_BASE_URL || "http://127.0.0.1:5173",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [{ name: "chromium", use: { ...devices["Desktop Chrome"] } }],
});
