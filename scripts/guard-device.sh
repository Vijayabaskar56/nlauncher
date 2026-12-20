#!/usr/bin/env bash
# PreToolUse hook: one agent session drives a device at a time. Reads the tool call as JSON on
# stdin (it carries session_id); exit 2 blocks the call and shows stderr to the agent.
#
# Judged, per segment of the command:
#   adb [-s <serial>] install | install-multiple | uninstall | shell input|am|cmd|pm ...
#   npx e2e run / e2e run / npm test in e2e/     (the suite is pinned to emulator-5554)
#   scripts/merge-check.sh <serial>
# A judged command takes or refreshes /tmp/nlauncher-device-<serial>.lock for this session. It is
# blocked while another session holds a lock used in the last 20 minutes; an older lock is taken
# over. Reads (screencap, dumpsys, logcat, getprop, ...) are never judged.
# Locks: scripts/device.sh status|release|steal <serial>. Test: bash scripts/guard-device.test.sh
set -euo pipefail

payload="$(cat)"
here="$(cd "$(dirname "$0")" && pwd)"
HOOK_PAYLOAD="$payload" HOOK_LIB="$here/lib" HOOK_ROOT="$(dirname "$here")" exec python3 -I -c '
import json, os, re, sys, time
sys.path.insert(0, os.environ["HOOK_LIB"])
from shell_segments import segments, program, basename

LOCK_DIR = os.environ.get("NLAUNCHER_DEVICE_LOCK_DIR", "/tmp")
STALE_SECONDS = 20 * 60
payload = json.loads(os.environ["HOOK_PAYLOAD"] or "{}")
command = (payload.get("tool_input") or {}).get("command") or ""
cwd = payload.get("cwd") or os.getcwd()
session = payload.get("session_id") or "unknown-session"

def e2e_serial():
    try:
        with open(os.path.join(os.environ["HOOK_ROOT"], "e2e", "e2e.config.ts")) as f:
            m = re.search(r"EMULATOR\s*=\s*[\x27\"]([^\x27\"]+)", f.read())
            if m:
                return m.group(1)
    except OSError:
        pass
    return "emulator-5554"

ADB_FLAGS_WITH_VALUE = {"-s", "-t", "-H", "-P", "-L"}
MUTATING_SHELL = {"input", "am", "cmd", "pm"}

def adb_target(argv, env):
    """(serial or None, True) when this adb call changes the device, else (None, False)."""
    serial, i = env.get("ANDROID_SERIAL"), 1
    while i < len(argv) and argv[i].startswith("-"):
        if argv[i] in ADB_FLAGS_WITH_VALUE:
            if argv[i] == "-s" and i + 1 < len(argv):
                serial = argv[i + 1]
            i += 2
        else:
            i += 1
    rest = argv[i:]
    if not rest:
        return None, False
    sub = rest[0]
    if sub in ("install", "install-multiple", "install-multi-package", "uninstall"):
        return serial, True
    if sub == "shell":
        words = []
        for a in rest[1:]:
            words.extend(a.split())
        while words and words[0].startswith("-"):
            words.pop(0)
        if words and basename(words[0]) in MUTATING_SHELL:
            return serial, True
    return None, False

def is_e2e_run(argv, dir_):
    if not argv:
        return False
    prog, rest = basename(argv[0]), [a for a in argv[1:] if not a.startswith("-")]
    if prog in ("npx", "pnpx", "bunx") and rest[:1] and basename(rest[0]) == "e2e":
        prog, rest = "e2e", rest[1:]
    if prog in ("npm", "pnpm", "yarn") and rest[:2] and rest[0] == "exec" and basename(rest[1]) == "e2e":
        prog, rest = "e2e", rest[2:]
    if prog == "e2e":
        return rest[:1] == ["run"]
    if prog in ("npm", "pnpm", "yarn"):
        args = list(argv[1:])
        target = dir_
        if "--prefix" in args:
            i = args.index("--prefix")
            if i + 1 < len(args):
                target = os.path.normpath(os.path.join(dir_, args[i + 1]))
            del args[i:i + 2]
        in_e2e = os.path.exists(os.path.join(target, "e2e.config.ts")) or basename(target) == "e2e"
        return in_e2e and (args[:1] in (["test"], ["t"]) or (args[:1] in (["run"], ["run-script"]) and args[1:2] == ["test"]))
    return False

def targets():
    """Serials this command would drive; None in the list means an adb call that names none."""
    found, dir_ = [], cwd
    for tokens in segments(command):
        env, argv = program(tokens)
        if not argv:
            continue
        if argv[0] == "cd":
            dest = argv[1] if len(argv) > 1 else os.path.expanduser("~")
            dir_ = os.path.normpath(os.path.join(dir_, os.path.expanduser(dest)))
            continue
        prog = basename(argv[0])
        if prog == "adb":
            serial, mutating = adb_target(argv, env)
            if mutating:
                found.append(serial)
        elif is_e2e_run(argv, dir_):
            found.append(e2e_serial())
        elif prog == "merge-check.sh" and len(argv) > 1:
            found.append(argv[1])
    return found

def read(path):
    try:
        with open(path) as f:
            return f.read().strip()
    except OSError:
        return ""

def take(serial):
    lock = os.path.join(LOCK_DIR, f"nlauncher-device-{serial}.lock")
    now = int(time.time())
    try:
        os.mkdir(lock)
    except FileExistsError:
        holder = read(os.path.join(lock, "session"))
        try:
            used = int(read(os.path.join(lock, "time")) or 0)
        except ValueError:
            used = 0
        age = now - used
        if holder and holder != session and age < STALE_SECONDS:
            sys.stderr.write(
                f"Blocked: {serial} is held by session {holder}, last used {age // 60} min {age % 60} s ago.\n"
                f"Wait for it, ask its owner, or, if that session is gone or done:\n"
                f"  scripts/device.sh steal {serial}\n"
                f"A lock unused for 20 minutes is taken over on its own. See: scripts/device.sh status\n"
            )
            sys.exit(2)
        if holder and holder != session:
            sys.stderr.write(f"device lock: took over {serial} from session {holder} (idle {age // 60} min)\n")
    with open(os.path.join(lock, "session"), "w") as f:
        f.write(session + "\n")
    with open(os.path.join(lock, "time"), "w") as f:
        f.write(f"{now}\n")
    with open(os.path.join(lock, "command"), "w") as f:
        f.write(command.splitlines()[0][:200] + "\n" if command else "\n")

found = targets()
if None in found:
    sys.stderr.write(
        "Blocked: this adb call changes a device but names none. Name it with -s <serial>:\n"
        "an unnamed adb call can land on the owner\x27s phone. `adb devices -l` lists serials.\n"
    )
    sys.exit(2)
for serial in dict.fromkeys(found):
    take(serial)
sys.exit(0)
'
