#!/usr/bin/env bash
# The gate, one Gradle build at a time across every agent and worktree on this machine.
#   scripts/gate.sh                                                   # unit tests (sdk + ui + notes + app) + debug builds (app, ui catalog)
#   scripts/gate.sh :app:testDebugUnitTest --tests '*LauncherLaunchTest*'
#   scripts/gate.sh :app:assembleStaging
# Waits for the shared lock, runs Gradle with two workers and a capped heap, stops the daemons on
# exit unless another Gradle build is running, and frees the lock. Parallel workers each starting a full-size Gradle overloaded the machine.
set -euo pipefail

cd "$(dirname "$0")/.."

lock=/tmp/nlauncher-gradle.lock
waited=0
until mkdir "$lock" 2>/dev/null; do
  if [ "$waited" -eq 0 ]; then echo "gate: another build holds $lock; waiting..." >&2; fi
  # A holder that died leaves its pid behind; take the lock over if that process is gone.
  holder="$(cat "$lock/pid" 2>/dev/null || true)"
  if [ -n "$holder" ] && ! kill -0 "$holder" 2>/dev/null; then
    echo "gate: holder pid $holder is gone; taking the lock over" >&2
    rm -f /tmp/nlauncher-gradle.lock/pid
    rmdir /tmp/nlauncher-gradle.lock 2>/dev/null || true
    continue
  fi
  sleep 10
  waited=$((waited + 10))
  if [ "$waited" -ge 3600 ]; then echo "gate: waited an hour for the lock; giving up" >&2; exit 1; fi
done
echo $$ > "$lock/pid"
# Our own daemon registry: other projects share this Gradle version, and their `gradlew --stop`
# stops every daemon in the default registry, killing a build of ours midway.
registry=(-Dorg.gradle.daemon.registry.base="$HOME/.gradle/nlauncher-daemons")
release() {
  # `--stop` stops every daemon of this Gradle version on the machine, so skip it while another
  # Gradle client (a build that bypassed the lock) is still running; that build keeps its daemon.
  # The wrapper starts as `java -jar …/gradle-wrapper.jar` (older ones as GradleWrapperMain), and other
  # projects on this machine share the Gradle version, so their builds count too.
  if pgrep -f 'gradle-wrapper\.jar|org\.gradle\.wrapper\.GradleWrapperMain' >/dev/null 2>&1; then
    echo "gate: another Gradle build is running; leaving the daemons up" >&2
  else
    ./gradlew --stop "${registry[@]}" >/dev/null 2>&1 || true
  fi
  rm -f /tmp/nlauncher-gradle.lock/pid
  rmdir /tmp/nlauncher-gradle.lock 2>/dev/null || true
}
trap release EXIT

# No task given (only flags such as -q, or nothing): run the default gate tasks.
has_task=0
for arg in "$@"; do case "$arg" in :*) has_task=1 ;; esac; done
if [ "$has_task" -eq 0 ]; then set -- "$@" :sdk:testDebugUnitTest :ui:testDebugUnitTest :app:testDebugUnitTest :notes:testReleaseUnitTest :app:assembleDebug :ui:catalog:assembleDebug; fi
./gradlew "$@" "${registry[@]}" --max-workers=2 -Dorg.gradle.jvmargs=-Xmx2560m
