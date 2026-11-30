# EngCoach: TOEIC Listening & Reading Practice App

EngCoach is a web app for practising TOEIC Listening & Reading. The question bank is generated with AI,
checked against the real TOEIC format, and imported into the app as complete Tests. It is a course project for CS2028.

## Features

- Sign up, log in, forgot and reset password (JWT).
- Practice Tests catalog: take a whole Test or tick only the Parts you want.
- Practice by Part (Part 1 to Part 7), using questions taken from the Tests.
- Screens that follow the real TOEIC format:
  - Part 1: photo with the choices A to D shown as letters only.
  - Part 2: only A, B and C are shown.
  - Parts 3 and 4: the three questions of one conversation or talk are shown together with one audio player.
  - Parts 6 and 7: the passage is shown on screen, and the questions of one passage are shown together.
- Listening audio generated with Kokoro TTS (male and female voices, pauses between sentences).
- Exam mode (Test attempts): countdown timer, automatic submit when time runs out, each audio can be played only once.
- Grading, AI explanations for wrong answers (Anthropic), and a full review of every question after submitting.
- Estimated TOEIC score (Listening, Reading, Total) and accuracy for each Part.
- The weakest Part is suggested on the My Progress page (it needs at least 5 questions in that Part).
- Review your mistakes (`/mistakes`), filtered by Part. A question leaves the list once its latest answer is correct.
- Attempt history, a score trend chart, and deleting attempts.

## Tech stack

| Part | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 3, Spring Security (JWT), Spring Data JPA |
| Database | MySQL (H2 in tests) |
| Frontend | React 18, Vite, React Router, Vitest |
| Question and audio generation | Python, kokoro-onnx, ffmpeg (see `tools/question-generator/README.md`) |
| CI | GitHub Actions: backend tests (Maven), frontend tests and build |

## Folder structure

```
backend/engcoach-backend   Spring Boot API
frontend                   React app
tools/question-generator   Tool that generates Tests, audio and images
docs                       Documentation and design notes
```

## Run locally

Requirements: JDK 21, Maven, Node.js 20, a running MySQL server.

1. Create a MySQL database named `engcoach`.
2. Start the backend with the `dev` profile (you must be inside `backend/engcoach-backend`).
   The profile supplies the local database password, a development-only JWT secret and the
   sample data. Without it the backend refuses to start unless `DB_PASSWORD` and `JWT_SECRET`
   are set:

   ```powershell
   cd backend\engcoach-backend
   mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

3. Start the frontend in another window:

   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

4. Open the address Vite prints, usually `http://localhost:5173`.

With the `dev` profile, the first start imports the generated Tests if they are available
(see the `ENGCOACH_IMPORT_GENERATED_TESTS` variable).

No email provider exists yet, so with the `dev` profile the password reset token is printed in the backend
log (`reset token = ...`). Other profiles never log it, which means password reset cannot be completed there
until real email delivery is added.

## Backend environment variables

| Variable | Default | Meaning |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://localhost:3306/engcoach` | Database address |
| `DB_USERNAME` | `root` | Database account |
| `DB_PASSWORD` | none (`1234` in the `dev` profile) | Database password. Required outside the `dev` profile |
| `JWT_SECRET` | none (a dev value in the `dev` profile) | Key used to sign JWTs, at least 32 characters. Required outside the `dev` profile |
| `ANTHROPIC_API_KEY` | empty | Key for the AI explanations. When empty, explanations show as unavailable |
| `ANTHROPIC_MODEL` | `claude-3-5-haiku-latest` | Model used for explanations |
| `ENGCOACH_SEED_SAMPLE_QUESTIONS` | `false` (`true` in the `dev` profile) | Load the sample questions |
| `ENGCOACH_IMPORT_GENERATED_TESTS` | `false` (`true` in the `dev` profile) | Import the Tests produced by the generator |
| `ENGCOACH_REFRESH_GENERATED_TESTS` | `false` (`true` in the `dev` profile) | Update a Test that already exists with the same title (use after regenerating audio) |
| `PORT` | `8080` | Backend port |

Never commit API keys or passwords. Set them as environment variables.

## Main API endpoints

| Method | Path | Description |
| --- | --- | --- |
| POST | `/auth/register`, `/auth/login` | Sign up and log in |
| GET | `/tests`, `/tests/{id}` | Test catalog and Test details |
| POST | `/attempts` | Start a Part practice or a Test |
| GET | `/attempts`, `/attempts/{id}` | Attempt history and one attempt |
| PUT | `/attempts/{id}/answers/{questionId}` | Save an answer |
| POST | `/attempts/{id}/submit` | Submit and grade |
| GET | `/attempts/{id}/score` | Estimated score and per-Part score of one attempt |
| GET | `/attempts/part-stats` | Accuracy by Part across all attempts |
| GET | `/attempts/mistakes?part=Part 5` | Latest wrong answers, optionally filtered by Part |
| DELETE | `/attempts/{id}` | Delete an attempt |

## Testing

```powershell
# Backend
cd backend\engcoach-backend
mvn test

# Frontend
cd frontend
npx vitest run
npx vite build
```

Every change goes through a Pull Request, and both test jobs in CI must pass before it is merged into `main`.

## About the estimated TOEIC score

The official ETS conversion tables are not public. The app makes a linear estimate from the share of correct answers
in each section (Listening is Parts 1 to 4, Reading is Parts 5 to 7), from 5 to 495 points per section.
A total score is shown only when the attempt covers both sections.
It is a rough guide, and a real exam score may differ.

## About the flashcard order

The product requirements list adaptive learning as out of scope (`chapter-03.../product-requirements.md`).
Vocabulary and flashcards were added later by the owner's decision, and the owner decided to keep one small piece of
scheduling in them (finding Q1):

- Each saved word has a Leitner box from 1 to 5 and a `nextReviewAt` time. Remembering a card moves it up one box and
  waits 2, 4, 7 or 14 days; forgetting it sends it back to box 1 and it returns after 10 minutes.
- The schedule only decides the order of a flashcard deck: the words that waited longest since their review come first.
  It never hides a card, and every word can be studied at any time. A deck holds 20 cards by default and at most 50,
  so later cards appear in later decks.
- The schedule does not choose what to learn, does not change the questions of a Test and is not shown on screen. It is
  a deliberate, limited exception to the requirements, not an adaptive learning path.

## Known limitation: sign-in session

The app keeps one access token and no refresh token (ADR-003).

- The token is valid for 3 hours from the moment of login, and the frontend stores it in `localStorage` so that a
  page refresh keeps the session. Any script running on the page can read `localStorage`, so if a cross-site
  scripting (XSS) bug were ever added, the token could be stolen. The frontend does not currently render user HTML.
- When the token expires, the next request returns 401 and the learner is signed out and must log in again. A
  2-hour mock test started late in a session can therefore end with a sign-out before the test is over. Answers
  that were already saved stay on the server, so signing in again and reopening the attempt restores them. An
  answer being saved at the exact moment of expiry is not saved.
- Changing this (a refresh token, or a cookie that scripts cannot read) needs a decision on how long a session
  should last and how it is stored. It is not part of the current scope.

## Generating Tests and audio

See `tools/question-generator/README.md` for how to generate Tests, audio and images, and how to load them into the app.
