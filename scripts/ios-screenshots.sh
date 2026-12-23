#!/usr/bin/env bash
# Install the simulator build of the iOS app, open each main screen (via the `-screen` launch
# argument, see screenRoute in shared/src/iosMain/.../IosApp.kt), screenshot it, and fail if the
# app crashed or is not running afterwards. Run on a Mac after the xcodebuild simulator build.
#
# The app shows the invented stories and generated pictures of docs/play/demo (iosApp/iosApp/DemoWorld.swift, debug
# builds only), so the App Store sets hold no real site, article or picture; a request for anything else fails the run.
#
# usage: scripts/ios-screenshots.sh [app] [out-dir]
#   IOS_SIMULATOR  simulator device type (default: iPhone 18 Pro; e.g. iPhone 18 Pro Max,
#                  iPad Pro 13-inch (M5)); this runner's own simulator of that type is reused (scripts/ios-sim.sh)
#   SCREEN_WAIT    seconds to let each screen load (default 10)
set -euo pipefail

APP="${1:-build/dd/Build/Products/Debug-iphonesimulator/iosApp.app}"
OUT="${2:-mac-build-out}"
BUNDLE_ID="com.code7.techupdates"
WAIT="${SCREEN_WAIT:-10}"
DEMO="$(cd "$(dirname "$0")/../docs/play/demo" && pwd)"
mkdir -p "$OUT"

# This runner's own simulator of the device type IOS_SIMULATOR (default iPhone 18 Pro), kept between runs:
# a new simulator downloads about 650 MB of Siri assets on its first boot (task 1473). One per runner, so
# parallel jobs on one Mac still never share a device (tasks 1002/1005). See scripts/ios-sim.sh.
# shellcheck source=scripts/ios-sim.sh
. "$(dirname "$0")/ios-sim.sh"
SIM_TYPE="${IOS_SIMULATOR:-iPhone 18 Pro}"
UDID="$(ios_sim_reuse tu "$SIM_TYPE")" || { echo "FAIL: no '$SIM_TYPE' simulator"; exit 1; }
cleanup() {
  local rc=$?
  ios_sim_release "$UDID"
  return "$rc"
}
trap cleanup EXIT
echo "Simulator: $SIM_TYPE ($UDID)"
xcrun simctl boot "$UDID"
xcrun simctl bootstatus "$UDID" -b >/dev/null
xcrun simctl status_bar "$UDID" override --time "9:41" --batteryState charged --batteryLevel 100 \
  --cellularBars 4 --wifiBars 3 || true
# Fresh install every run: the simulator is reused, so remove the last run's app and its data first.
xcrun simctl uninstall "$UDID" "$BUNDLE_ID" >/dev/null 2>&1 || true
xcrun simctl install "$UDID" "$APP"

xcrun simctl ui "$UDID" appearance light

# The invented story that has an article and comments.
STORY_ID=9001

STARTED="$(date '+%Y-%m-%d %H:%M:%S')"
shot() { # name, route
  xcrun simctl terminate "$UDID" "$BUNDLE_ID" 2>/dev/null || true
  xcrun simctl launch "$UDID" "$BUNDLE_ID" -demoWorld "$DEMO" -screen "$2" >/dev/null
  sleep "$WAIT"
  # Not `| grep -q`: grep exiting early would break the pipe and fail under pipefail.
  if ! grep -q "$BUNDLE_ID" <<<"$(xcrun simctl spawn "$UDID" launchctl list)"; then
    echo "FAIL: $BUNDLE_ID is not running ${WAIT}s after opening $2"
    exit 1
  fi
  xcrun simctl io "$UDID" screenshot "$OUT/ios-$1.png" >/dev/null 2>&1
  echo "ios-$1.png <- $2"
}

# In the order of the App Store listing.
shot news news
shot reader "story/$STORY_ID"
shot comments "comments/$STORY_ID"
shot foryou foryou
shot library library
shot settings settings

xcrun simctl spawn "$UDID" log show --start "$STARTED" --predicate 'process == "iosApp"' --style compact \
  > "$OUT/ios-app.log" 2>&1 || true
if grep -E "Uncaught Kotlin exception|Terminating app|EXC_|fatal error" "$OUT/ios-app.log"; then
  echo "FAIL: the app crashed (see $OUT/ios-app.log)"
  exit 1
fi
if ! grep -q "DemoWorld seeded" "$OUT/ios-app.log" || grep "DemoWorld violation" "$OUT/ios-app.log"; then
  echo "FAIL: the invented stories were not on, or the app asked for something else (see $OUT/ios-app.log)"
  exit 1
fi
if find ~/Library/Logs/DiagnosticReports -name 'iosApp-*' -newermt "$STARTED" 2>/dev/null | grep .; then
  echo "FAIL: crash report written"
  exit 1
fi
xcrun simctl status_bar "$UDID" clear || true
echo "OK: $(ls "$OUT"/ios-*.png | wc -l | tr -d ' ') screenshots in $OUT"
