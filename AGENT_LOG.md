# What the coding agent got wrong

The agent is Claude Code. Every entry is a mistake that really happened, in the order in which it was found. "Caught by" is a test, a review, CI, or trying the program.

## 1. Error handling covered only the addresses that a controller knows

- **What:** The handlers that turn every error into `{"message": …}` were methods of the controller. For an unknown address or a wrong method, Spring never reaches a controller, so the answer had Spring's own body. That breaks criterion F1.
- **Caught by:** a test, `f1_unknown_addresses_and_methods_too`, in the first run.
- **Fix:** The handlers moved to a `@RestControllerAdvice` class (`Errors.java`).
- **Rule added to AGENTS.md:** Errors are handled in one place for the whole application, and the tests also call addresses that don't exist.

## 2. A test that failed on correct behaviour

- **What:** To make sure that no class names leak, the tests refused the text `quiz.` in an error message. The correct message "…a question that isn't in this quiz." ends the same way.
- **Caught by:** the first test run.
- **Fix:** The test now looks for `quiz.A`, which is how a class name of this package would start.
- **Rule:** none. It cost one run.

## 3. The accessibility test couldn't start

- **What:** The test opened its page with `browser.newPage()`. The axe library refuses such pages.
- **Caught by:** the first run of the browser tests.
- **Fix:** The test uses the page that Playwright gives it, and sets the width and the colour scheme there.
- **Rule:** none.

## 4. Two of the eight hidden tests in the comparison were wrong

- **What:** The task `draft` asks for a new field `chosen`, but an older test for A2 allows no new field, so no solution could pass. The three tests of `flag` shared one database and saw each other's flags.
- **Caught by:** reading the failures after the first full run. One way of asking had failed four times in a row with the same, odd message.
- **Fix:** Both tests were corrected and checked against the solutions that were already there. Only the four runs of these two tasks were repeated. The first runs are in `results/first-run-wrong-tests/`.
- **Rule added to AGENTS.md:** Before a test decides about somebody else's work, show that a correct solution passes it.

## 5. The agent in the comparison could read the hidden tests

- **What:** The check left compiled tests in `server/target`. In a trial run, the agent found them and read what they expect.
- **Caught by:** reading the trial run's transcript.
- **Fix:** The folder is deleted after each check. The trial run used a throwaway task and isn't in the results.
- **Rule:** none; it concerns only this comparison.
