# EngCoach frontend

React single-page app for EngCoach (TOEIC Listening & Reading practice). It calls the backend REST API only.

Parent documents: [project README](../../../README.md), [user guide](../../../chapter-09-ai-documentation-communication/docs/user-guide.md), [developer guide](../../../chapter-09-ai-documentation-communication/docs/developer-guide.md).

## Prerequisites

Node.js 20 or later (CI uses 20; 22 was used when this was checked) and the backend running on `http://localhost:8080`.

## Commands

Run in this folder (`chapter-06-ai-coding-pair-programming/taskflow-app/frontend`).

| Purpose | Command | Observed on 2026-12-10 |
|---|---|---|
| Install | `npm ci` | exit 0 |
| Dev server | `npm run dev` (opens `http://localhost:5173`) | Not run (needs the backend) |
| Tests | `npm test` | `Test Files 30 passed (30)`, `Tests 232 passed (232)` |
| Production build | `npm run build` | `built in 1.37s` |

## Talking to the backend

In development, Vite proxies these paths to `http://localhost:8080`: `/auth`, `/parts`, `/attempts`, `/tests`, `/streak` and `/vocab` (see `vite.config.js`). While the backend is not running, every proxied request (for example `/tests`) returns HTTP 500 from the dev server; pages load but show load errors. Start the backend first. To use another backend, set `VITE_DEV_API_TARGET` before `npm run dev`. For a deployed build on another origin, set `VITE_API_BASE_URL` (see `.env.example`) and set `CORS_ALLOWED_ORIGINS` on the backend. No deployment URL is recorded in this repository.

## Pages

| Route | Page | Needs login |
|---|---|---|
| `/login`, `/register`, `/forgot-password`, `/reset-password` | account pages | no |
| `/dashboard` | home with statistics and shortcuts | yes |
| `/practice` | Test catalog and Part selection | yes |
| `/practice/:attemptId` | taking a Test or Part practice | yes |
| `/result/:attemptId` | score and answer review | yes |
| `/progress` | history, score trend, delete attempt | yes |
| `/mistakes` | wrong answers to review | yes |
| `/vocabulary`, `/vocabulary/review` | saved words and flashcards | yes |

Any other path redirects to `/dashboard`. Logged-out users are sent to `/login`; a 401 from the API ends the session.

## Source layout (`src`)

`pages/` screens (each with its test), `components/` shared pieces, `api/` request helpers, `auth/` session context, `flows/` multi-screen tests (learner journey, session expiry mid-test), `test/` test setup, `theme.js` and `theme.css` light and dark theme. Slice notes: `SLICE-*-NOTES.md`.

## Tests

Vitest with jsdom and Testing Library. Besides page tests there are accessibility checks (contrast, focus ring, timer colours). The one end-to-end browser scenario lives in `../e2e` and runs only in CI.
