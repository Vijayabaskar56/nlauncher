#!/usr/bin/env bash
# Compare a recorded v2 screenshot against the design reference.
# Usage: scripts/v2-diff.sh <screen>
# Masks the status bar (top 36 px) and any "Keyboard" node area from the spec's
# nodes/<screen>.txt, compares at fuzz 3%, writes build/v2-diff/<screen>-diff.png
# and prints the share of changed pixels.
set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "usage: $0 <screen>" >&2
  exit 2
fi

screen="$1"
root="$(cd "$(dirname "$0")/.." && pwd)"
spec="${V2_SPEC_DIR:-/Users/vijayabaskar/work/design/v2-spec}"
generated="$root/app/build/outputs/roborazzi/v2/$screen.png"
# A production render has the design screen's name plus "-production"; it is diffed
# against that design screen's reference and node dump, with documented omissions visible.
ref_screen="$screen"
if [[ "$screen" == *-production && ! -f "$spec/ref/$screen.png" ]]; then
  ref_screen="${screen%-production}"
fi
reference="$spec/ref/$ref_screen.png"
nodes="$spec/nodes/$ref_screen.txt"
outdir="$root/build/v2-diff"
out="$outdir/$screen-diff.png"

if [[ ! -f "$generated" ]]; then
  echo "missing generated screenshot: $generated" >&2
  echo "run: ./gradlew :app:recordRoborazziDebug --tests '*V2ScreenshotTest*'" >&2
  exit 1
fi
if [[ ! -f "$reference" ]]; then
  echo "missing reference: $reference" >&2
  exit 1
fi

gen_size="$(magick identify -format '%wx%h' "$generated")"
ref_size="$(magick identify -format '%wx%h' "$reference")"
if [[ "$gen_size" != "$ref_size" ]]; then
  echo "size mismatch: generated $gen_size, reference $ref_size" >&2
  exit 1
fi
width="${gen_size%x*}"
height="${gen_size#*x}"

work="$(mktemp -d "${TMPDIR:-/tmp}/v2-diff.XXXXXX")"
trap 'rm -rf "$work"' EXIT

# Collect mask rectangles: status bar first, then every Keyboard node.
rects="$work/rects.txt"
python3 - "$nodes" "$width" > "$rects" <<'PY'
import json, os, sys
nodes_path, width = sys.argv[1], int(sys.argv[2])
rects = [(0, 0, width, 36)]
if os.path.exists(nodes_path):
    for line in open(nodes_path, encoding="utf-8"):
        line = line.strip()
        if not line.startswith("{"):
            continue
        try:
            node = json.loads(line)
        except Exception:
            continue
        tokens = node.get("name", "").replace("/", " ").split()
        if not any(token.lower() == "keyboard" for token in tokens):
            continue
        box = node.get("abs")
        if isinstance(box, list) and len(box) == 4:
            x, y, w, h = (int(round(float(v))) for v in box)
            if w > 0 and h > 0:
                rects.append((x, y, w, h))
for x, y, w, h in rects:
    print(f"{x}\t{y}\t{w}\t{h}")
PY

draw=()
while IFS=$'\t' read -r x y w h; do
  draw+=("rectangle ${x},${y} $((x + w - 1)),$((y + h - 1))")
done < "$rects"
draw_args="${draw[*]}"

gen_masked="$work/gen.png"
ref_masked="$work/ref.png"
magick "$generated" -alpha off -fill black -draw "$draw_args" "$gen_masked"
magick "$reference" -alpha off -fill black -draw "$draw_args" "$ref_masked"

mkdir -p "$outdir"
set +e
metric="$(magick compare -fuzz 3% -metric AE "$gen_masked" "$ref_masked" "$out" 2>&1 >/dev/null)"
status=$?
set -e
if [[ $status -gt 1 ]]; then
  echo "magick compare failed: $metric" >&2
  exit "$status"
fi

changed="$(python3 -c 'import sys; print(int(round(float(sys.argv[1].split()[0]))))' "$metric" 2>/dev/null || true)"
if [[ -z "$changed" ]]; then
  echo "could not read compare metric: $metric" >&2
  exit 1
fi

python3 - "$screen" "$width" "$height" "$changed" "$rects" "$out" <<'PY'
import sys
screen, width, height, changed, rects_path, out = (
    sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5], sys.argv[6],
)
total = width * height
keyboards = max(0, sum(1 for _ in open(rects_path)) - 1)
share = 100.0 * changed / total
print(
    f"{screen}: {changed} of {total} px changed ({share:.2f}% at fuzz 3%); "
    f"status bar masked, keyboard regions masked: {keyboards}; diff: {out}"
)
PY
