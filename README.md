# Quiz review

Take a short quiz, see what you missed and why, and retry only the missed questions until none is left. Java 21, Spring Boot and React.

It is also a small study of working with a coding agent: the [acceptance criteria](ACCEPTANCE.md) were committed before any code, each change went through a pull request, and the agent's mistakes are written down in [AGENT_LOG.md](AGENT_LOG.md).

![The review of a quiz: the chosen answer, the right one and the reason for each missed question](docs/review.png)

## Run it

You need Java 21 or newer, Maven, Node 22 and `make`.

```sh
make run     # http://127.0.0.1:8070, sign in as ada / ada-demo or ben / ben-demo
make test    # server tests
make e2e     # browser tests; uses an installed Chrome
make compare # the comparison below; needs a signed-in Claude Code
```

The data is in `server/data/` or `data/`, depending on where you start the server. Delete the folder to start again.

## How it works

- **Scoring is on the server.** The browser gets no right answers or explanations before it submits.
- **One result for each attempt.** Submitting locks the attempt's row. A second submission, even at the same moment, gets the first result back.
- **Retry missed** makes a new attempt with only the missed questions. Asking twice gives the same retry.
- **Somebody else's attempt** looks exactly like one that doesn't exist (404).

The tests carry the numbers of the criteria in their names. I also broke the server in eight ways (no lock, no owner check, no CSRF check and others), and the tests caught all eight.

## Does it help to give the agent criteria?

Eight small server tasks, each given to the same agent and model twice: with a bare prompt of one to three sentences, and with acceptance criteria and the conventions in [AGENTS.md](AGENTS.md). Hidden tests decide. After a failure, the agent gets the failed tests' messages and tries again, at most three times.

| | Bare prompt | Criteria and conventions |
|---|---:|---:|
| Passed at the first try | 1 of 8 | 8 of 8 |
| Rework rounds, all tasks together | 11 | 0 |
| Not solved after three more rounds | 2 | 0 |
| Time, all tasks together | 32 min | 29 min |

By task: [results/table.md](results/table.md). Every conversation and diff: [results/transcripts](results/transcripts).

**Read this with care:**

- **Part of the difference is there by design.** The hidden tests check the written criteria, and the bare prompt doesn't mention most of them. So this shows what it costs to leave the criteria out. It doesn't show that the agent works better with them.
- **It is a small sample:** eight tasks, one run each, one model (`claude-haiku-5-5`), one codebase.
- **The rework messages were short.** They say "expected 400, but was 204", without the input. A colleague would explain more, and the two unsolved tasks might then have been solved.
- **I corrected two of the hidden tests after the first run.** They were wrong: no solution could pass `draft`, and the tests of `flag` disturbed each other. Only those two tasks were run again, both ways. Before the correction, the table said 0 of 8 and 6 of 8. The first runs are in [results/first-run-wrong-tests](results/first-run-wrong-tests).

How the comparison works in detail: [experiment/README.md](experiment/README.md).

## Limits

- Made-up quizzes and two demo accounts with public passwords. The server listens only on this computer.
- No page for writing quizzes, no sign-up and no password reset.
- An attempt that you leave isn't offered again in the list.

## Who wrote what

The coding agent (Claude Code) wrote everything in this repository: the criteria, the code, the tests, the comparison and this text. The repository's owner chose the project and reviewed the pull requests before they were merged.
