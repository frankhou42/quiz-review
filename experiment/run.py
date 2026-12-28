"""Gives small server tasks to a coding agent, with a bare prompt and with acceptance criteria.

    python3 experiment/run.py --out results          # all eight tasks, both ways: 16 runs
    python3 experiment/run.py --table results        # only the table again

Every run starts from the same commit of the server in a new folder. The agent never sees the
hidden tests. After it says that it's done, they run; if they fail, it gets the names and
messages of the failed tests and tries again, at most three times.
"""

import argparse
import getpass
import json
import re
import shutil
import subprocess
import sys
import tempfile
import time
from datetime import UTC, datetime
from pathlib import Path

ROOT = Path(__file__).parents[1]
BASE = "8355230f22851b0024beac08b1f1abb531434abd"  # the commit of the server that all runs start from
MODEL = "claude-haiku-5-5"
ROUNDS = 3
WAYS = {"bare": "Bare prompt", "criteria": "Criteria and conventions"}


def prompt(task: dict, way: str) -> str:
    if way == "bare":
        return task["ask"]
    rules = "\n".join(f"- {c}" for c in task["criteria"])
    return (
        f"{task['ask']}\n\nAcceptance criteria:\n{rules}\n\n"
        "Follow AGENTS.md. ACCEPTANCE.md describes the product as it is. Write a test for each"
        " criterion above and run all tests before you finish."
    )


def workspace(way: str) -> Path:
    folder = Path(tempfile.mkdtemp(prefix="quiz-"))
    files = subprocess.run(["git", "archive", BASE], cwd=ROOT, capture_output=True, check=True)
    subprocess.run(["tar", "-x", "-C", folder], input=files.stdout, check=True)
    shutil.rmtree(folder / ".github")
    (folder / "AGENT_LOG.md").unlink()
    if way == "bare":
        (folder / "AGENTS.md").unlink()
        (folder / "ACCEPTANCE.md").unlink()
    subprocess.run("git init -q && git add -A && git -c user.name=x -c user.email=x@example.com"
                   " commit -qm start && git tag start", shell=True, cwd=folder, check=True)  # fmt: skip
    return folder


def agent(folder: Path, text: str, again: bool) -> list[dict]:
    """One turn of the agent. Personal settings and other tools stay out of it."""
    r = subprocess.run(
        ["claude", "-p", text, *(["--continue"] if again else []), "--model", MODEL,
         "--setting-sources", "project", "--strict-mcp-config", "--tools", "Read,Edit,Write,Bash",
         "--permission-mode", "acceptEdits", "--allowedTools", "Bash(mvn *),Bash(cd *),Bash(ls *),"
         "Bash(cat *),Bash(grep *),Bash(find *),Bash(git *),Bash(make *),Bash(head *),"
         "Bash(tail *),Bash(sed *),Bash(echo *)",
         "--max-budget-usd", "2", "--output-format", "stream-json", "--verbose"],
        cwd=folder, capture_output=True, text=True, timeout=1500, stdin=subprocess.DEVNULL,
    )  # fmt: skip
    lines = [json.loads(x) for x in r.stdout.splitlines() if x.startswith("{")]
    if not any(x.get("type") == "result" for x in lines):
        raise RuntimeError(f"the agent gave no result: {r.stderr[-500:]} {r.stdout[-500:]}")
    return lines


def check(folder: Path, task: str) -> dict:
    """Runs the hidden tests and the tests that were there before, then takes them away again."""
    tests = folder / "server/src/test/java/quiz"
    mine = [ROOT / "experiment/tests/Base.java", ROOT / f"experiment/tests/{task.capitalize()}Test.java"]
    kept = tests.parent.parent / "kept"
    shutil.move(tests, kept)  # the agent's own tests may be wrong, so they don't decide
    tests.mkdir()
    for f in mine:
        shutil.copy(f, tests)
    old = subprocess.run(["git", "show", f"{BASE}:server/src/test/java/quiz/ApiTest.java"],
                         cwd=ROOT, capture_output=True, check=True)  # fmt: skip
    text = old.stdout.decode()
    if task == "draft":  # this task adds a field that the older test for A2 doesn't allow
        fields = 'List.of("id", "text", "choices")'
        assert fields in text
        text = text.replace(fields, 'List.of("id", "text", "choices", "chosen")')
    (tests / "ApiTest.java").write_text(text)
    shutil.rmtree(folder / "server/target", ignore_errors=True)
    r = subprocess.run(["mvn", "-q", "-B", "-o", "test"], cwd=folder / "server",
                       capture_output=True, text=True, timeout=600)  # fmt: skip
    shutil.rmtree(tests)
    shutil.move(kept, tests)
    # The compiled hidden tests are in there. In a trial run, the agent found and read them.
    shutil.rmtree(folder / "server/target", ignore_errors=True)
    lines = [x[8:] for x in r.stdout.splitlines() if x.startswith("[ERROR]")]
    failed = sorted(set(re.findall(r"quiz\.(\w+Test\.\w+) -- Time", "\n".join(lines))))
    return {"passed": r.returncode == 0, "failed": failed, "says": tell(r.stdout)}


def tell(out: str) -> str:
    """What a developer would copy into the chat: the summary of failures, without the rest."""
    keep, on = [], False
    for line in out.splitlines():
        on = on or bool(re.match(r"\[ERROR\] (Failures|Errors):|\[ERROR\] COMPILATION", line))
        if on and line.startswith("[ERROR] Failed to execute"):
            break
        if on:
            keep.append(line.replace("[ERROR] ", ""))
    return "\n".join(keep)[:3000]


def clean(lines: list[dict], folder: Path) -> list[dict]:
    """The conversation without what describes this computer or this account."""
    out = []
    for x in lines:
        if x.get("type") in ("assistant", "user"):
            out.append({"type": x["type"], "content": x["message"]["content"]})
        elif x.get("type") == "result":
            keep = ("num_turns", "duration_ms", "total_cost_usd", "result", "is_error")
            out.append({"type": "result", **{k: x.get(k) for k in keep}})
    text = json.dumps(out, ensure_ascii=False)
    for path in {str(folder), str(folder.resolve())}:
        text = text.replace(path, "/work")
    text = text.replace(str(Path.home()), "/home")
    return json.loads(re.sub(rf"\b{re.escape(getpass.getuser())}\b", "someone", text))


def one(task: dict, way: str, out: Path) -> dict:
    folder, start = workspace(way), time.monotonic()
    talk, checks = [], []
    text = prompt(task, way)
    for i in range(1 + ROUNDS):
        talk += [{"type": "prompt", "content": text}, *clean(agent(folder, text, i > 0), folder)]
        checks.append(check(folder, task["id"]))
        if checks[-1]["passed"]:
            break
        text = "Some tests of ours fail with your change:\n\n" + checks[-1]["says"]
    subprocess.run(["git", "add", "-A"], cwd=folder)
    diff = subprocess.run(["git", "diff", "--cached", "start", "--", ":!*/target/*"], cwd=folder,
                          capture_output=True, text=True).stdout  # fmt: skip
    name = f"{task['id']}-{way}"
    (out / "transcripts").mkdir(parents=True, exist_ok=True)
    (out / "transcripts" / f"{name}.json").write_text(
        json.dumps(talk, indent=1, ensure_ascii=False) + "\n")  # fmt: skip
    (out / "transcripts" / f"{name}.diff").write_text(diff)
    shutil.rmtree(folder)
    results = [t for t in talk if t["type"] == "result"]
    return {
        "task": task["id"], "way": way, "first_try": checks[0]["passed"],
        "solved": checks[-1]["passed"], "rework_rounds": len(checks) - 1,
        "failed_per_round": [c["failed"] for c in checks],
        "seconds": round(time.monotonic() - start), "turns": sum(r["num_turns"] for r in results),
        # The cost of a continued session includes what came before it.
        "cost_usd": round(max(r["total_cost_usd"] for r in results), 4),
    }  # fmt: skip


def table(rows: list[dict]) -> str:
    out = ["| Task | " + " | ".join(WAYS.values()) + " |", "|---|---|---|"]

    def cell(r):
        if r["first_try"]:
            return "passed at once"
        n = r["rework_rounds"]
        rounds = f"{n} more round{'s' if n > 1 else ''}"
        return f"passed after {rounds}" if r["solved"] else f"not solved after {rounds}"

    for t in dict.fromkeys(r["task"] for r in rows):
        two = {r["way"]: r for r in rows if r["task"] == t}
        out.append(f"| {t} | " + " | ".join(cell(two[w]) if w in two else "–" for w in WAYS) + " |")

    def line(name, f):
        out.append(f"| **{name}** | " + " | ".join(
            f([r for r in rows if r["way"] == w]) for w in WAYS) + " |")  # fmt: skip

    line("Passed at once", lambda r: f"{sum(x['first_try'] for x in r)} of {len(r)}")
    line("Rework rounds, total", lambda r: str(sum(x["rework_rounds"] for x in r)))
    line("Not solved", lambda r: str(sum(not x["solved"] for x in r)))
    return "\n".join(out) + "\n"


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("--out", type=Path)
    p.add_argument("--table", type=Path)
    p.add_argument("--tasks", type=Path, default=ROOT / "experiment/tasks.json")
    a = p.parse_args()
    if a.table:
        print(table([json.loads(x) for x in (a.table / "runs.jsonl").read_text().splitlines()]))
        return
    tasks = json.loads(a.tasks.read_text())
    a.out.mkdir(parents=True, exist_ok=True)
    file = a.out / "runs.jsonl"
    rows = [json.loads(x) for x in file.read_text().splitlines()] if file.exists() else []
    done = {(r["task"], r["way"]) for r in rows}
    for i, t in enumerate(tasks):
        for way in list(WAYS)[:: 1 if i % 2 == 0 else -1]:  # the first way alternates
            if (t["id"], way) in done:
                continue
            rows.append(one(t, way, a.out))
            with file.open("a") as f:
                f.write(json.dumps(rows[-1]) + "\n")
            print(json.dumps(rows[-1]), flush=True)
    version = subprocess.run(["claude", "--version"], capture_output=True, text=True).stdout.strip()
    head = subprocess.run(["git", "rev-parse", "HEAD"], cwd=ROOT, capture_output=True, text=True)
    (a.out / "manifest.json").write_text(json.dumps({
        "finished": datetime.now(UTC).isoformat(timespec="seconds"), "agent": version,
        "model": MODEL, "start_commit": BASE, "commit": head.stdout.strip(),
        "command": "python3 " + " ".join(sys.argv), "rounds_at_most": ROUNDS}, indent=2) + "\n")  # fmt: skip
    (a.out / "table.md").write_text(table(rows))
    print(table(rows))


if __name__ == "__main__":
    main()
