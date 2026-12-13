#!/usr/bin/env bash
# Install the simulator build of the iOS app, open each main screen (via the `-screen` launch
# argument, see screenRoute in shared/src/iosMain/.../IosApp.kt), screenshot it, and fail if the
# app crashed or is not running afterwards. Run on a Mac after the xcodebuild simulator build.
#
# usage: scripts/ios-screenshots.sh [app] [out-dir]
#   IOS_SIMULATOR  simulator device type (default: iPhone 18 Pro; e.g. iPhone 18 Pro Max,
#                  iPad Pro 13-inch (M5)); a throwaway simulator of that type is created and deleted
#   SCREEN_WAIT    seconds to let each screen load (default 10)
set -euo pipefail

APP="${1:-build/dd/Build/Products/Debug-iphonesimulator/iosApp.app}"
OUT="${2:-mac-build-out}"
BUNDLE_ID="com.code7.techupdates"
WAIT="${SCREEN_WAIT:-10}"
mkdir -p "$OUT"

# Its own simulator of the device type IOS_SIMULATOR (default iPhone 18 Pro), created for this run and
# deleted on exit, so parallel jobs on one Mac never share a device (tasks 1002/1005; same as WotW).
SIM_TYPE="${IOS_SIMULATOR:-iPhone 18 Pro}"
UDID="$(xcrun simctl create "tu-shots-$$" "$SIM_TYPE")" || { echo "FAIL: cannot create a '$SIM_TYPE' simulator"; exit 1; }
cleanup() {
  local rc=$?
  xcrun simctl shutdown "$UDID" >/dev/null 2>&1 || true
  xcrun simctl delete "$UDID" >/dev/null 2>&1 || true
  return "$rc"
}
trap cleanup EXIT
echo "Simulator: $SIM_TYPE ($UDID)"
xcrun simctl boot "$UDID"
xcrun simctl bootstatus "$UDID" -b >/dev/null
xcrun simctl status_bar "$UDID" override --time "9:41" --batteryState charged --batteryLevel 100 \
  --cellularBars 4 --wifiBars 3 || true
xcrun simctl install "$UDID" "$APP"

# A current front-page story for the reader and discussion screens.
STORY_ID="$(curl -fsS 'https://hn.algolia.com/api/v1/search?tags=front_page&hitsPerPage=1' |
  python3 -c 'import json, sys; print(json.load(sys.stdin)["hits"][0]["objectID"])')"
echo "Story: $STORY_ID"

STARTED="$(date '+%Y-%m-%d %H:%M:%S')"
shot() { # name, route
  xcrun simctl terminate "$UDID" "$BUNDLE_ID" 2>/dev/null || true
  xcrun simctl launch "$UDID" "$BUNDLE_ID" -screen "$2" >/dev/null
  sleep "$WAIT"
  # Not `| grep -q`: grep exiting early would break the pipe and fail under pipefail.
  if ! grep -q "$BUNDLE_ID" <<<"$(xcrun simctl spawn "$UDID" launchctl list)"; then
    echo "FAIL: $BUNDLE_ID is not running ${WAIT}s after opening $2"
    exit 1
  fi
  xcrun simctl io "$UDID" screenshot "$OUT/ios-$1.png" >/dev/null 2>&1
  echo "ios-$1.png <- $2"
}

shot news news
shot foryou foryou
shot library library
shot settings settings
shot reader "story/$STORY_ID"
shot comments "comments/$STORY_ID"

xcrun simctl spawn "$UDID" log show --start "$STARTED" --predicate 'process == "iosApp"' --style compact \
  > "$OUT/ios-app.log" 2>&1 || true
if grep -E "Uncaught Kotlin exception|Terminating app|EXC_|fatal error" "$OUT/ios-app.log"; then
  echo "FAIL: the app crashed (see $OUT/ios-app.log)"
  exit 1
fi
if find ~/Library/Logs/DiagnosticReports -name 'iosApp-*' -newermt "$STARTED" 2>/dev/null | grep .; then
  echo "FAIL: crash report written"
  exit 1
fi
xcrun simctl status_bar "$UDID" clear || true
echo "OK: $(ls "$OUT"/ios-*.png | wc -l | tr -d ' ') screenshots in $OUT"
