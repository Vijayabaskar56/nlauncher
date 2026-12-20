#!/usr/bin/env bash
# PreToolUse hook: keep e2e runs small while working. Reads the tool call as JSON on stdin; exit 2
# blocks the call and shows stderr to the agent.
#
# Judges only segments that run the suite: `npx e2e run`, `e2e run`, or `npm test` / `npm run test`
# in e2e/ (its package.json maps test to `e2e run`). Such a run must name 1 to 3 test files, unless
# the segment carries E2E_FULL=1: the deliberate whole-suite run once the work is done.
# Test: bash scripts/guard-e2e-full.test.sh
set -euo pipefail

payload="$(cat)"
here="$(cd "$(dirname "$0")" && pwd)"
HOOK_PAYLOAD="$payload" HOOK_LIB="$here/lib" exec python3 -I -c '
import json, os, sys
sys.path.insert(0, os.environ["HOOK_LIB"])
from shell_segments import segments, program, basename

payload = json.loads(os.environ["HOOK_PAYLOAD"] or "{}")
command = (payload.get("tool_input") or {}).get("command") or ""
cwd = payload.get("cwd") or os.getcwd()
MAX_FILES = 3

def e2e_args(argv, dir_):
    """The arguments after `run` when this segment runs the e2e suite, else None."""
    if not argv:
        return None
    prog, rest = basename(argv[0]), argv[1:]
    if prog in ("npx", "pnpx", "bunx"):
        rest = [a for a in rest if not a.startswith("-")] if rest and rest[0].startswith("-") else rest
        if rest and basename(rest[0]) == "e2e":
            prog, rest = "e2e", rest[1:]
    if prog in ("npm", "pnpm", "yarn") and rest[:1] == ["exec"] and len(rest) > 1 and basename(rest[1]) == "e2e":
        prog, rest = "e2e", rest[2:]
    if prog == "e2e":
        return rest[1:] if rest[:1] == ["run"] else None
    if prog in ("npm", "pnpm", "yarn"):
        prefix = None
        args = list(rest)
        if "--prefix" in args:
            i = args.index("--prefix")
            prefix = args[i + 1] if i + 1 < len(args) else None
            del args[i:i + 2]
        target = os.path.normpath(os.path.join(dir_, prefix)) if prefix else dir_
        if not os.path.exists(os.path.join(target, "e2e.config.ts")) and basename(target) != "e2e":
            return None
        if args[:1] in (["test"], ["t"]):
            return args[1:]
        if args[:1] in (["run"], ["run-script"]) and args[1:2] == ["test"]:
            return args[2:]
    return None

dir_ = cwd
for tokens in segments(command):
    env, argv = program(tokens)
    if argv[:1] == ["cd"]:
        dest = argv[1] if len(argv) > 1 else os.path.expanduser("~")
        dir_ = os.path.normpath(os.path.join(dir_, os.path.expanduser(dest)))
        continue
    args = e2e_args(argv, dir_)
    if args is None or env.get("E2E_FULL") == "1":
        continue
    files = [a for a in args if a.endswith(".e2e.ts")]
    globbed = [a for a in files if any(c in a for c in "*?[{")]
    if files and not globbed and len(files) <= MAX_FILES:
        continue
    if globbed:
        why = f"names files by a pattern ({globbed[0]}), which can match any number of them"
    elif not files:
        why = "names no test file, so it runs the whole suite"
    else:
        why = f"names {len(files)} test files (at most {MAX_FILES})"
    sys.stderr.write(
        f"Blocked: this e2e run {why}.\n"
        "While working, run only the files for what changed:\n"
        "  npx e2e run tests/<file>.e2e.ts [up to 3 files]\n"
        "After a merge: tests/smoke.e2e.ts and tests/home.e2e.ts, then at most 3 flow files.\n"
        "The whole suite runs once, when the work is done: E2E_FULL=1 npx e2e run\n"
    )
    sys.exit(2)
sys.exit(0)
'
