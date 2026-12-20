#!/usr/bin/env bash
# Device locks taken by the guard-device hook (scripts/guard-device.sh).
#   scripts/device.sh status [<serial>]   who holds each device, and how long ago it was used
#   scripts/device.sh release <serial>    free a device you are done with
#   scripts/device.sh steal <serial>      take a device from a session that is gone or done
# A lock lives in /tmp/nlauncher-device-<serial>.lock and records the holder's session id and the
# time of its last device command. One unused for 20 minutes is taken over by the next command.
set -euo pipefail

dir="${NLAUNCHER_DEVICE_LOCK_DIR:-/tmp}"
stale=$((20 * 60))

usage() { sed -n '2,7p' "$0" | sed 's/^# \{0,1\}//' >&2; exit 64; }

describe() {
  local lock="$1" serial holder used now age state
  serial="${lock#"$dir"/nlauncher-device-}"; serial="${serial%.lock}"
  holder="$(cat "$lock/session" 2>/dev/null || echo '?')"
  used="$(cat "$lock/time" 2>/dev/null || echo 0)"
  now="$(date +%s)"; age=$((now - used))
  if [ "$age" -ge "$stale" ]; then state="stale"; else state="held"; fi
  printf '%s\t%s\tsession %s\tused %dm%02ds ago\t%s\n' "$serial" "$state" "$holder" $((age / 60)) $((age % 60)) \
    "$(cat "$lock/command" 2>/dev/null || true)"
}

cmd="${1:-}"; serial="${2:-}"
case "$cmd" in
  status)
    if [ -n "$serial" ]; then
      if [ -d "$dir/nlauncher-device-$serial.lock" ]; then describe "$dir/nlauncher-device-$serial.lock"; else echo "$serial	free"; fi
      exit 0
    fi
    shopt -s nullglob
    locks=("$dir"/nlauncher-device-*.lock)
    if [ "${#locks[@]}" -eq 0 ]; then echo "no device locks"; exit 0; fi
    for lock in "${locks[@]}"; do describe "$lock"; done
    ;;
  release)
    [ -n "$serial" ] || usage
    lock="$dir/nlauncher-device-$serial.lock"
    if [ ! -d "$lock" ]; then echo "$serial is not locked"; exit 0; fi
    for leaf in session time command; do [ ! -e "$lock/$leaf" ] || rm -- "$lock/$leaf"; done
    rmdir "$lock"
    echo "released $serial"
    ;;
  steal)
    [ -n "$serial" ] || usage
    lock="$dir/nlauncher-device-$serial.lock"
    if [ ! -d "$lock" ]; then echo "$serial is not locked; your next device command takes it"; exit 0; fi
    echo "stealing $serial from session $(cat "$lock/session" 2>/dev/null || echo '?')"
    # Mark it unused since the epoch: the next judged command, from this session, takes it over.
    echo 0 > "$lock/time"
    echo "steal requested by pid $$" > "$lock/command"
    echo "your next device command on $serial takes the lock"
    ;;
  *) usage ;;
esac
