#!/usr/bin/env bash
# PreToolUse hook: refuse a whole-suite e2e run unless it is the deliberate final run.
# Reads the tool call as JSON on stdin. Exit 2 blocks the call and shows stderr to the agent.
set -euo pipefail

command="$(jq -r '.tool_input.command // empty')"

# Only e2e runs are judged.
if ! grep -Eq '(^|[^[:alnum:]_-])e2e run([^[:alnum:]_-]|$)' <<<"$command"; then
  exit 0
fi
# A run that names test files, or the agreed final full run, may go ahead.
if grep -Eq 'tests/[^[:space:]]+\.e2e\.ts' <<<"$command" || grep -q 'E2E_FULL=1' <<<"$command"; then
  exit 0
fi

echo "Blocked: this runs the whole e2e suite. While working, run only the files for what changed:" >&2
echo "  npx e2e run tests/<file>.e2e.ts [tests/<other>.e2e.ts ...]" >&2
echo "The whole suite runs once, when the work is done, prefixed with E2E_FULL=1." >&2
exit 2
