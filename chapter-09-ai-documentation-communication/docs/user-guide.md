# EngCoach user guide

For learners who use EngCoach to practise the TOEIC Listening & Reading test. This guide describes only what the app does today. Related: [project README](../../README.md), [project handover](project-handover.md) for known limits.

## What EngCoach offers

- Full Tests (all 7 Parts, timed) and practice on chosen Parts of a Test.
- Automatic scoring and an estimated TOEIC score.
- An AI explanation for each wrong answer, when the explanation service is available.
- A history of your attempts, a score trend, a list of your mistakes, saved vocabulary with flashcards, and a study streak.

EngCoach covers Listening and Reading only. It has no Writing or Speaking practice and does not adapt the questions to you.

## 1. Create an account and log in

1. Open the app (locally `http://localhost:5173`; see the [project README](../../README.md) for how to start it).
2. Choose **Create an account**, enter an email and a password, and submit. The password must have at least 8 characters and at most 72 bytes (a very long password is rejected with a message). Email addresses are not case sensitive.
3. Later, log in with the same email and password. Your session lasts 3 hours; after that you are sent back to the login page.

If you forget your password, choose **Forgot your password?** and enter your email. In the current version no email is sent: the reset link works only on a development setup where the token is printed in the server log. On a normal setup the reset cannot be completed yet (see the handover).

## 2. Find your way around

After login you land on the Dashboard. It shows your average score, how many tests you completed, your study streak, and shortcuts: **Full Test**, **Practice by Test**, **My Progress**, **Review Mistakes** and **Vocabulary**. The menu takes you to the same places.

## 3. Choose what to practise

Open **Practice**. You see the published Tests. For each Test you can:

- take the whole Test (all 7 Parts in one timed session), or
- choose only the Parts you want ("Or choose your Parts", with **Select all**).

If no Test is published yet, the page says so.

## 4. Take a test

- A Full Test has a countdown of 2 hours. The remaining time is kept by the server, so it stays correct if you leave and come back.
- Your answers are saved as you go. If you close the page and return to the same attempt, your saved answers are still there.
- Listening audio can be played **once** in exam mode. The page says "Exam mode: you can listen only once."
- The question navigator lists all questions so you can jump between them.
- You can start the attempt over; this clears your answers and audio plays for that attempt, and asks you to confirm first.
- When the time reaches zero the test is submitted automatically. If the submit fails, the app retries and shows the result once a retry succeeds. After the time has run out, answers can no longer be changed.
- To finish early, submit for grading and confirm.

If your session expires in the middle of a test (after 3 hours), the app takes you to the login page; log in again and continue.

## 5. Read your result

After submitting, the result page shows your score, the number of correct and incorrect answers, and **Review all answers**:

- for each question: your answer and the correct answer;
- for each wrong answer: an AI explanation. If the explanation service was not available, the page says "The explanation for this question is unavailable right now." and you can ask for it again later. Your score never depends on the explanation;
- the audio script for listening questions.

The score is an estimate, 5 to 495 points per section (Listening: Parts 1 to 4; Reading: Parts 5 to 7). A total is shown only when the attempt covers both sections. It is a linear estimate, not the official ETS conversion, so a real exam score may differ.

## 6. See your progress

**My Progress** shows completed attempts, average accuracy, a score trend chart, accuracy per Part, a suggested weakest Part (needs at least 5 questions in that Part), and your attempt history. You can delete an attempt; deletion is permanent and asks you to confirm.

## 7. Review your mistakes

**Review Mistakes** lists the questions you got wrong, up to 30 at a time, and can be filtered by Part. A question leaves the list once your latest answer to it is correct.

## 8. Vocabulary and flashcards

**Vocabulary** lets you save words. When you type a word, its meaning is filled in for you if the lookup finds it. **Study flashcards** shows a deck (20 cards by default). Mark each card "I remembered" or "Still learning". Cards you forgot return sooner; every word can be studied at any time.

## Troubleshooting

| Problem | What to do |
|---|---|
| Sign-up says the email is already registered | Log in instead, or use another email |
| Redirected to login unexpectedly | Your 3-hour session ended; log in again |
| Explanation says unavailable | Try again later from the result page; the score is unaffected |
| A page says it could not load | Choose **Try again**; check that the backend is running |
