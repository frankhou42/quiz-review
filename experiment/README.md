# Do acceptance criteria help the agent?

Eight small server tasks, each given to the same agent and model twice: once as one or two sentences (what to add, its address and the shape of the answer), and once with acceptance criteria, `AGENTS.md`, `ACCEPTANCE.md` and the request to write and run tests. Which way goes first alternates from task to task.

- **Start:** every run gets a new folder with the same commit of the server. The bare runs don't have `AGENTS.md` and `ACCEPTANCE.md`.
- **Check:** hidden tests in `tests/`, plus the tests that existed before. They were committed before the first run.
- **Rework:** if the check fails, the agent gets the failed tests' names and messages and tries again, at most three times.
- **Kept:** every conversation and the final diff, in `results/transcripts/`. Folder names and the user name of the computer are replaced.

**What this can't show.** The hidden tests check the written criteria. So the bare runs are judged by rules that they were never told, and part of the difference is there by design. The comparison answers "what does leaving the criteria out cost?", not "is the agent smarter with them?". It is also a small sample: eight tasks, one run each way, one model, one codebase.

A trial run with a ninth, throwaway task came first. It isn't in the results. It showed that the agent could find the hidden tests in the compiled files, which was fixed before the real runs.
