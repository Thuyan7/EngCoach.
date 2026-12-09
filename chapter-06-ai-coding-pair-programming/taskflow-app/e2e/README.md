# EngCoach end-to-end scenario (P8.3, N9)

One Playwright scenario, Chromium only: register, log out, log in, Part 5 practice, submit, result, history.
It runs against the real backend and the real frontend. It is run by the CI job `End-to-end journey`; running it by
hand needs the same setup.

1. MySQL (or any database the backend accepts), the backend with no `ANTHROPIC_API_KEY` and the sample question bank:
   `DB_URL=... DB_PASSWORD=... JWT_SECRET=<32+ chars> ENGCOACH_SEED_SAMPLE_QUESTIONS=true java -jar backend/engcoach-backend/target/engcoach-backend-*.jar`
2. The frontend: `cd frontend && npm ci && VITE_DEV_API_TARGET=http://127.0.0.1:8080 npm run dev -- --host 127.0.0.1`
3. The scenario: `cd e2e && npm ci && npx playwright install chromium && npx playwright test`

The scenario registers a fresh user with a time-stamped email each run and leaves it in the database, so use a
throwaway database. It assumes the sample bank's first two Part 5 questions (see the comment in the spec).
