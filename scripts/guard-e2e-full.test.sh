#!/bin/bash
# Run: bash scripts/guard-e2e-full.test.sh  (prints FAIL lines and a summary; exit 1 on any failure)
set -u
HOOK="$(cd "$(dirname "$0")" && pwd)/guard-e2e-full.sh"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
fails=0; total=0
# t <command> <expected exit> [cwd]
t() {
  total=$((total + 1))
  printf '%s' "{\"tool_input\":{\"command\":$(printf '%s' "$1" | jq -Rs .)},\"cwd\":\"${3:-$ROOT}\"}" | bash "$HOOK" 2>/dev/null
  got=$?
  if [ "$got" != "$2" ]; then fails=$((fails + 1)); echo "FAIL got=$got want=$2 :: $1"; fi
}
# Diagnostics that mention a run, but do not start one
t 'pgrep -fl "e2e run"' 0
t 'ps -axo pid,command | grep -E "e2e run|gradlew|agent-device"' 0
t 'grep -rn "npx e2e run" AGENTS.md docs/' 0
t 'echo "cd e2e && npx e2e run; done"' 0
t 'git log --grep "e2e run"' 0
# One to three named files
t 'cd e2e && npx e2e run tests/search.e2e.ts' 0
t 'cd e2e && npx e2e run tests/smoke.e2e.ts tests/home.e2e.ts' 0
t 'cd e2e && npx e2e run tests/a.e2e.ts tests/b.e2e.ts tests/c.e2e.ts' 0
t 'npx e2e run tests/search.e2e.ts --grep "opens Chrome"' 0 "$ROOT/e2e"
t 'cd e2e && npx e2e run tests/tags.e2e.ts 2>&1 | tail -40' 0
# Four files, or none, block
t 'cd e2e && npx e2e run tests/a.e2e.ts tests/b.e2e.ts tests/c.e2e.ts tests/d.e2e.ts' 2
t 'cd e2e && npx e2e run' 2
t 'npx e2e run' 2 "$ROOT/e2e"
t 'e2e run' 2 "$ROOT/e2e"
t 'cd e2e && npx e2e run 2>&1 | tail -20' 2
t 'cd e2e && npx --yes e2e run' 2
t 'cd e2e && npx e2e run tests/' 2
t 'ls; cd e2e; npx e2e run' 2
# npm test in e2e/ runs `e2e run`
t 'cd e2e && npm test' 2
t 'npm run test' 2 "$ROOT/e2e"
t 'npm --prefix e2e test' 2
t 'cd e2e && npm test -- tests/search.e2e.ts' 0
t 'npm test' 0 "$ROOT"
# The deliberate whole-suite run
t 'cd e2e && E2E_FULL=1 npx e2e run' 0
t 'cd e2e && E2E_FULL=1 npm test' 0
t 'E2E_FULL=1 npx e2e run tests/a.e2e.ts tests/b.e2e.ts tests/c.e2e.ts tests/d.e2e.ts' 0 "$ROOT/e2e"
# E2E_FULL=1 counts only on the segment that runs
t 'echo E2E_FULL=1 && cd e2e && npx e2e run' 2
# A glob can name any number of files
t 'cd e2e && npx e2e run tests/*.e2e.ts' 2
t 'cd e2e && npx e2e run tests/{a,b,c,d}.e2e.ts' 2
t 'cd e2e && npx e2e run tests/s?arch.e2e.ts' 2
# A heredoc body is text, not a command; the command after it is still judged
t $'cat > notes.md <<\'EOF\'\nThe owner\'s rule:\ncd e2e && npx e2e run\nEOF' 0
t $'cat > notes.md <<EOF\nnpx e2e run\nEOF\ncd e2e && npx e2e run' 2
t $'git commit -F - <<\'EOF\'\nnpx e2e run tests/a.e2e.ts\nEOF' 0
echo "$((total - fails))/$total passed"
[ "$fails" -eq 0 ]
