#!/usr/bin/env bash
# Run the Maestro regression flows for one suite, re-run failed flows once, report PASS/FLAKY/FAIL.
# Usage: scripts/regression.sh <android|ios> <smoke|full|tablet> [--device <id>]
# Env:   MAESTRO (maestro binary), OUT_DIR (default build/regression), GITHUB_STEP_SUMMARY (optional)
# Exit:  0 all flows PASS or FLAKY, 1 any flow FAIL, 2 bad usage or no device.
set -euo pipefail

usage() { echo "Usage: $0 <android|ios> <smoke|full|tablet> [--device <id>]" >&2; exit 2; }

[ $# -ge 2 ] || usage
PLATFORM=$1 SUITE=$2
shift 2
case $PLATFORM in android | ios) ;; *) usage ;; esac
case $SUITE in smoke | full | tablet) ;; *) usage ;; esac
DEVICE=
if [ $# -gt 0 ]; then
  [ $# -eq 2 ] && [ "$1" = --device ] && [ -n "$2" ] || usage
  DEVICE=$2
fi

cd "$(dirname "$0")/.."
REPORT="python3 scripts/regression_report.py"

MAESTRO=${MAESTRO:-}
if [ -z "$MAESTRO" ]; then
  if command -v maestro > /dev/null; then MAESTRO=maestro; else MAESTRO=$HOME/.maestro/bin/maestro; fi
fi
export MAESTRO_DISABLE_UPDATE_CHECK=true
OUT_DIR=${OUT_DIR:-build/regression}
mkdir -p "$OUT_DIR/artifacts"

# Device check.
if [ "$PLATFORM" = android ]; then
  devices=$(adb devices | awk 'NR>1 && $2=="device" {print $1}')
  if [ -n "$DEVICE" ]; then
    grep -qxF "$DEVICE" <<< "$devices" || { echo "Android device '$DEVICE' is not listed by 'adb devices' as online." >&2; exit 2; }
  else
    [ -n "$devices" ] || { echo "No Android device or emulator online in 'adb devices'." >&2; exit 2; }
  fi
else
  booted=$(xcrun simctl list devices booted 2>&1 | grep -F '(Booted)' || true)
  [ -n "$booted" ] || { echo "No booted iOS simulator in 'xcrun simctl list devices booted'." >&2; exit 2; }
  if [ -n "$DEVICE" ]; then
    grep -qF "$DEVICE" <<< "$booted" || { echo "iOS simulator '$DEVICE' is not booted." >&2; exit 2; }
  fi
fi
DEV=()
[ -z "$DEVICE" ] || DEV=(--device "$DEVICE")

# Maestro's PORTRAIT is the natural orientation: the tall window on an iPad, the wide one on the tablet emulator
# (the flows' default).
ORIENT=()
[ "$PLATFORM" != ios ] || ORIENT=(-e TALL=PORTRAIT -e WIDE=LANDSCAPE_LEFT)

# The emulator's adb transport can drop for a few seconds under load ("device offline");
# wait until it answers before each Maestro run so a blip between runs is not a failure.
wait_device() {
  [ "$PLATFORM" = android ] || return 0
  local i
  for i in $(seq 30); do
    adb ${DEVICE:+-s "$DEVICE"} shell true < /dev/null > /dev/null 2>&1 && return 0
    sleep 2
  done
  echo "warning: adb device not responding after 60 s" >&2
}

# A previous aborted run (R5) can leave airplane mode on; every flow needs the network at the start.
if [ "$PLATFORM" = android ]; then
  wait_device
  adb ${DEVICE:+-s "$DEVICE"} shell cmd connectivity airplane-mode disable < /dev/null > /dev/null 2>&1 || true
  # R11 opens a web reader link: without this Chrome takes it (the choice is lost when the app is uninstalled).
  adb ${DEVICE:+-s "$DEVICE"} shell pm set-app-links-user-selection --user 0 --package com.code7.techupdates true \
    agent7jacob-7177.github.io < /dev/null > /dev/null 2>&1 || true
  # Feed stories open in Chrome, which on a fresh emulator stops at its first-run page: switch that off.
  # Chrome reads this file only as the debug app, and only on emulator and userdebug images.
  adb ${DEVICE:+-s "$DEVICE"} shell "echo 'chrome --disable-fre --no-default-browser-check --no-first-run' \
    > /data/local/tmp/chrome-command-line && am set-debug-app --persistent com.android.chrome \
    && am force-stop com.android.chrome" < /dev/null > /dev/null 2>&1 || true
fi

# Warm-up: the first driver start is slow and flaky.
for i in 1 2 3; do
  wait_device
  "$MAESTRO" ${DEV[@]+"${DEV[@]}"} hierarchy > /dev/null 2>&1 && break
  [ "$i" -lt 3 ] || echo "warning: Maestro warm-up failed 3 times; running the flows anyway" >&2
  [ "$i" -lt 3 ] && sleep 10
done

# Run the suite. Maestro's session close (driver uninstall) from the warm-up can still be running
# and takes the adb transport offline for a moment, so let it finish first.
sleep 5
wait_device
"$MAESTRO" ${DEV[@]+"${DEV[@]}"} test ${ORIENT[@]+"${ORIENT[@]}"} .maestro --include-tags "$SUITE" --format junit \
  --output "$OUT_DIR/junit.xml" --debug-output "$OUT_DIR/artifacts" || true
[ -s "$OUT_DIR/junit.xml" ] || { echo "Maestro wrote no JUnit report; see output above." >&2; exit 1; }

# Re-run each failed flow once.
reruns=()
while IFS= read -r flow; do
  [ -n "$flow" ] || continue
  name=$(basename "$flow" .yaml)
  echo "Re-running failed flow $flow"
  wait_device
  "$MAESTRO" ${DEV[@]+"${DEV[@]}"} test ${ORIENT[@]+"${ORIENT[@]}"} "$flow" --format junit --output "$OUT_DIR/rerun-$name.xml" \
    --debug-output "$OUT_DIR/artifacts" < /dev/null || true
  [ -s "$OUT_DIR/rerun-$name.xml" ] && reruns+=("$OUT_DIR/rerun-$name.xml")
done < <($REPORT failed "$OUT_DIR/junit.xml")

table=$($REPORT summary "$OUT_DIR/junit.xml" ${reruns[@]+"${reruns[@]}"})
echo
echo "$table"
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  { echo "### Regression: $PLATFORM $SUITE"; echo; echo "$table"; echo; } >> "$GITHUB_STEP_SUMMARY"
fi
# A tag that matches no flow must not pass as green (header + separator = 2 lines).
[ "$(wc -l <<< "$table")" -gt 2 ] || { echo "No flow ran for suite '$SUITE'." >&2; exit 1; }
! grep -q '| FAIL |$' <<< "$table"
