# Acceptance criteria

Written and committed before any code. Each criterion has a number, and the tests name the number that they check. If a criterion changes later, the change is a commit of its own with the reason.

## The product

A learner takes a short quiz, sees the score, and reviews every question that went wrong: their own answer, the right answer, and why. Then they retry only the missed questions until none is left.

Made-up quizzes and accounts only. Out of scope: writing quizzes, sign-up, password reset, timers, leaderboards.

## A. Taking a quiz

- **A1** A signed-in learner sees the list of quizzes with title and number of questions.
- **A2** Starting a quiz creates an attempt and shows its questions with their choices. The right answers and explanations are **not** in anything the server sends before the attempt is submitted.
- **A3** A learner can skip a question. Submitting with skipped questions is allowed, after the page says how many are skipped.
- **A4** Each question has exactly one right choice.

## B. Scoring

- **B1** The score is the number of right answers out of all questions of the attempt. A skipped question counts as wrong.
- **B2** The server computes the score. Nothing that the browser sends can set it.
- **B3** Submitting the same attempt again returns the first result unchanged, also when the answers differ and when two submissions arrive at the same moment. It never creates a second result.
- **B4** An answer for a question that isn't in the attempt, or a choice that doesn't belong to the question, is refused with 400, and nothing is saved. The same goes for two answers to one question.

## C. Review

- **C1** After submitting, the review lists every missed question in quiz order with the learner's answer, the right answer and the explanation.
- **C2** A skipped question is shown as "You skipped this question", not as an empty or wrong answer.
- **C3** With no missed questions, the page says so and offers no retry.
- **C4** The review of an attempt that wasn't submitted is refused with 409.

## D. Retry missed

- **D1** "Retry missed" creates a new attempt that holds only the questions missed in that attempt, in quiz order.
- **D2** The old attempt and its score don't change.
- **D3** A retry can be retried, until nothing is missed. A retry of an attempt without missed questions is refused with 409.
- **D4** Asking twice for a retry of the same attempt gives the same retry, not two.

## E. Access

- **E1** Without a sign-in, every `/api` address except signing in answers 401.
- **E2** Another learner's attempt answers 404 for reading, submitting, reviewing and retrying, the same as an attempt that doesn't exist, so that nobody can find out which IDs exist.
- **E3** Requests that change something need a CSRF token.
- **E4** Passwords are stored hashed.

## F. Errors and the page

- **F1** Errors have a JSON body with a message that a learner can understand. No stack trace, class name or SQL.
- **F2** If submitting fails, the chosen answers stay on the page and can be sent again.
- **F3** Everything works with the keyboard alone. After moving to another view, the focus is on its heading.
- **F4** No automatic accessibility finding (axe, WCAG 2 A and AA) in any view, in light and dark mode, and nothing is cut off at a width of 320 pixels.
- **F5** Right and wrong are never shown by colour alone.

## Done

Tests for every criterion above pass from a fresh clone and in CI, and the page was tried by hand in a browser.
