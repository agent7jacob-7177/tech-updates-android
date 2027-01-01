#!/usr/bin/env bash
# The Topics picture of both iPhone App Store sets on a Mac (task 3338): a tap path, so Maestro takes it and not
# scripts/ios-screenshots.sh. Needs a simulator build of the app. The app shows the invented stories of docs/play/demo.
# Writes store/ios/screenshots/iphone-{6.3,6.9}in/06-topics.png, RGB without alpha.
#
# usage: scripts/iphone-topics-screenshot.sh [app]
set -euo pipefail
cd "$(dirname "$0")/.."
APP="${1:-build/dd/Build/Products/Debug-iphonesimulator/iosApp.app}"
MAESTRO="${MAESTRO:-$(command -v maestro || echo "$HOME/.maestro/bin/maestro")}"
WORK="$(mktemp -d)"
UDID=""
# This runner's own simulators, so a device in use by something else is never touched.
# shellcheck source=scripts/ios-sim.sh
. scripts/ios-sim.sh
cleanup() { [ -z "$UDID" ] || ios_sim_release "$UDID"; rm -rf "$WORK"; }
trap cleanup EXIT

take() { # simulator, set, WxH
  local started file out="store/ios/screenshots/$2/06-topics.png"
  UDID="$(ios_sim_reuse tu "$1")" || { echo "FAIL: no '$1' simulator" >&2; exit 1; }
  xcrun simctl boot "$UDID" 2>/dev/null || true
  xcrun simctl bootstatus "$UDID" -b > /dev/null
  xcrun simctl status_bar "$UDID" override --time "9:41" --batteryState charged --batteryLevel 100 \
    --cellularBars 4 --wifiBars 3
  xcrun simctl ui "$UDID" appearance light
  xcrun simctl uninstall "$UDID" com.code7.techupdates > /dev/null 2>&1 || true
  xcrun simctl install "$UDID" "$APP"
  started="$(date '+%Y-%m-%d %H:%M:%S')"
  "$MAESTRO" --device "$UDID" test -e DEMO="$PWD/docs/play/demo" --debug-output "$WORK/$2" \
    .maestro/store/topics.yaml < /dev/null
  xcrun simctl spawn "$UDID" log show --start "$started" --predicate 'process == "iosApp"' --style compact > "$WORK/$2.log"
  if ! grep -q "DemoWorld seeded" "$WORK/$2.log" || grep "DemoWorld violation" "$WORK/$2.log"; then
    echo "FAIL: the invented stories were not on, or the app asked for something else" >&2
    exit 1
  fi
  file="$(find "$WORK/$2" -name store-topics.png -print | head -1)"
  [ -n "$file" ] || { echo "FAIL: no picture for $2" >&2; exit 1; }
  swift scripts/flatten-png.swift "$file" "$out"
  [ "$(sips -g pixelWidth -g pixelHeight "$out" | awk '/pixel/ {printf "%s ", $2}')" = "${3%x*} ${3#*x} " ] ||
    { echo "FAIL: $out has the wrong size" >&2; exit 1; }
  ios_sim_release "$UDID"
  echo "$out"
}

take "iPhone 18 Pro" iphone-6.3in 1206x2622
take "iPhone 18 Pro Max" iphone-6.9in 1320x2868
