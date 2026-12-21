#!/usr/bin/env python3
"""Starts the mod on a dedicated server with runServer and stops it again.

Fails on a crash, a timeout or a warning or error from Lost Tales.
Run it from the repository root after the build.
"""

import os
import queue
import re
import signal
import subprocess
import sys
import threading
import time
from dataclasses import dataclass, field
from pathlib import Path

RUN_DIR = Path("eclipse")
OUTPUT_DIR = Path("build/server-start")
START_TIMEOUT = 15 * 60
RUN_TIME = 10
STOP_TIMEOUT = 3 * 60

# A server doesn't need the game assets.
COMMAND = [
    "./gradlew", "--console=plain", "--stacktrace", "runServer",
    "-x", "getAssets", "-x", "getAssetsIndex",
]

# A 1.7.10 server only starts once the EULA is accepted.
EULA = "eula=true\n"

# Same world every run. Offline, so no Mojang login is needed.
SERVER_PROPERTIES = """\
level-seed=losttales
online-mode=false
snooper-enabled=false
server-ip=127.0.0.1
"""

DONE = re.compile(r"\]: Done \(([0-9.,]+)s\)! For help")
ENTRY = re.compile(
    r"^\[(\d\d:\d\d:\d\d)\] \[([^\]]*)/(TRACE|DEBUG|INFO|WARN|ERROR|FATAL)\]"
    r"(?: \[([^\]]*)\])?: ?(.*)$")
LOGS = [RUN_DIR / "logs" / "fml-server-latest.log", RUN_DIR / "logs" / "latest.log"]
MOD_ID = "losttales"
LISTED = 20
# Lines that show why a start failed.
FAULT = re.compile(r"Exception in thread|Caused by:|---- Minecraft Crash Report ----|"
                   r"^\S*(Error|Exception)\b")
# FML puts this in front of each line of a printed stack trace.
PRINTED = re.compile(r"\[java\.lang\.Throwable\$WrappedPrintStream:println:\d+\]: ")
PATCH = re.compile(rf"\[{MOD_ID}\] (Patched|Installed) ")


@dataclass
class Entry:
    time: str
    thread: str
    level: str
    logger: str
    mod: str
    message: str
    more: list = field(default_factory=list)

    def text(self):
        return "\n".join([self.message] + self.more)

    def key(self):
        return (self.time, self.thread, self.level, self.message)


def prepare():
    RUN_DIR.mkdir(parents=True, exist_ok=True)
    OUTPUT_DIR.mkdir(parents=True, exist_ok=True)
    (RUN_DIR / "eula.txt").write_text(EULA, encoding="utf-8")
    (RUN_DIR / "server.properties").write_text(SERVER_PROPERTIES, encoding="utf-8")


def start():
    server = subprocess.Popen(
        COMMAND, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace",
        start_new_session=True)
    lines = queue.Queue()

    def forward():
        with (OUTPUT_DIR / "console.log").open("w", encoding="utf-8") as console:
            for line in server.stdout:
                sys.stdout.write(line)
                sys.stdout.flush()
                console.write(line)
                lines.put(line)
        lines.put(None)

    reader = threading.Thread(target=forward, daemon=True)
    reader.start()
    return server, lines, reader


def wait_for_done(lines, deadline):
    """Waits for the "Done" line. Returns "up", "closed" or "late", and the load time once up."""
    while True:
        left = deadline - time.monotonic()
        if left <= 0:
            return "late", None
        try:
            line = lines.get(timeout=left)
        except queue.Empty:
            return "late", None
        if line is None:
            return "closed", None
        match = DONE.search(line)
        if match:
            return "up", match.group(1)


def stop(server):
    """Types "stop" on the console. Returns False when the server had to be killed."""
    try:
        server.stdin.write("stop\n")
        server.stdin.flush()
    except OSError:
        pass
    try:
        server.wait(timeout=STOP_TIMEOUT)
        return True
    except subprocess.TimeoutExpired:
        kill(server)
        return False


def kill(server):
    try:
        os.killpg(server.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    server.wait()


def read_entries(path):
    entries = []
    if not path.is_file():
        return entries
    with path.open(encoding="utf-8", errors="replace") as log:
        for line in log:
            line = line.rstrip("\n")
            match = ENTRY.match(line)
            if match:
                at, thread, level, tag, message = match.groups()
                logger, _, mod = (tag or "").partition("/")
                entries.append(Entry(at, thread, level, logger, mod, message))
            elif entries:
                entries[-1].more.append(line)
    return entries


def from_lost_tales(entry):
    text = entry.text().lower()
    return entry.mod == MOD_ID or MOD_ID in text or "lost tales" in text


def is_problem(entry):
    """Any fatal error, or a warning, error or stack trace from Lost Tales."""
    if entry.level == "FATAL":
        return True
    if not from_lost_tales(entry):
        return False
    return entry.level in ("WARN", "ERROR") or entry.logger == "STDERR"


def count(n, one, many):
    return f"{n} {one if n == 1 else many}"


def read_logs():
    entries = {}
    for path in LOGS:
        for entry in read_entries(path):
            entries.setdefault(entry.key(), entry)
    return list(entries.values())


def quote(entry, lines=15):
    text = [f"[{entry.time}] [{entry.thread}/{entry.level}] {entry.message}"]
    text += entry.more[:lines]
    if len(entry.more) > lines:
        text.append(f"... {len(entry.more) - lines} more lines")
    return "\n".join(text)


def console_fault(lines=25):
    """The console from the first fault line on, or its last lines if there is none."""
    path = OUTPUT_DIR / "console.log"
    if not path.is_file():
        return []
    console = [PRINTED.sub("", line.rstrip("\n"))
               for line in path.open(encoding="utf-8", errors="replace")]
    for index, line in enumerate(console):
        if FAULT.search(line):
            return console[index:index + lines]
    return console[-lines:]


def write_summary(lines):
    text = "\n".join(lines) + "\n"
    path = os.environ.get("GITHUB_STEP_SUMMARY")
    if path:
        with open(path, "a", encoding="utf-8") as summary:
            summary.write(text)
    else:
        print(text)


def main():
    problems = []
    prepare()
    print("::group::Server console")
    server, lines, reader = start()
    state, load_time = wait_for_done(lines, time.monotonic() + START_TIMEOUT)
    killed = False
    if state == "up":
        time.sleep(RUN_TIME)
        if server.poll() is not None:
            problems.append("The server shut down before it got `stop`.")
        elif not stop(server):
            killed = True
            problems.append(f"The server did not stop within {STOP_TIMEOUT // 60} minutes "
                            "of `stop`.")
    elif state == "late":
        killed = True
        kill(server)
        problems.append(f"The server did not finish loading within {START_TIMEOUT // 60} "
                        "minutes.")
    else:
        server.wait()
        problems.append("The server shut down before it finished loading.")
    reader.join(timeout=30)
    print("::endgroup::")

    if not killed and server.returncode != 0:
        problems.append(f"`runServer` ended with exit code {server.returncode}.")
    if state == "up" and not killed and not (RUN_DIR / "world" / "level.dat").is_file():
        problems.append("The server saved no world.")

    for crash in sorted((RUN_DIR / "crash-reports").glob("*.txt")):
        problems.append(f"The server wrote a crash report, `{crash.name}`.")
        print(f"::group::{crash.name}")
        print(crash.read_text(encoding="utf-8", errors="replace"))
        print("::endgroup::")

    entries = read_logs()
    if not entries:
        problems.append("The server wrote no log.")
    found = [e for e in entries if is_problem(e)]
    fatal = sum(1 for e in found if e.level == "FATAL")
    if fatal:
        problems.append(f"The log has {count(fatal, 'fatal error', 'fatal errors')}.")
    if len(found) > fatal:
        problems.append("Lost Tales logged "
                        f"{count(len(found) - fatal, 'warning or error', 'warnings or errors')}.")
    others = [e for e in entries if e.level in ("WARN", "ERROR") and not is_problem(e)]
    patched = sorted({e.message for e in entries if PATCH.match(e.message)})

    summary = ["### Server start", ""]
    if problems:
        summary += ["Failed:", ""]
        summary += [f"- {p}" for p in problems]
        summary += ["", "The server logs are kept with the run as `server-logs`."]
        for problem in problems:
            print(f"::error title=Server start::{problem.replace('`', '')}")
    else:
        summary.append(f"The server started in {load_time} s and stopped cleanly after "
                       f"{RUN_TIME} s. Lost Tales logged no warnings or errors.")
    if state != "up":
        summary += ["", "The console:", "", "```"]
        summary += console_fault()
        summary.append("```")
    if found:
        summary += ["", "What the log says:", "", "```"]
        summary += [quote(e) for e in found[:LISTED]]
        if len(found) > LISTED:
            summary.append(f"... and {len(found) - LISTED} more")
        summary.append("```")
    summary += ["", f"Lost Tales patches applied on the server: {len(patched)}."]
    if patched:
        summary += ["", "<details><summary>Patches</summary>", ""]
        summary += [f"- {p[len(MOD_ID) + 3:]}" for p in patched]
        summary += ["", "</details>"]
    if others:
        summary += ["", "<details><summary>Warnings and errors from Forge and other mods: "
                    f"{len(others)}</summary>", "", "```"]
        summary += [quote(e, lines=3) for e in others[:LISTED]]
        if len(others) > LISTED:
            summary.append(f"... and {len(others) - LISTED} more")
        summary += ["```", "", "</details>"]
    write_summary(summary)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
