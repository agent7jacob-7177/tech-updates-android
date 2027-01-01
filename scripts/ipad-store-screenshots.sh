#!/usr/bin/env bash
# iPad 13" App Store screenshots on a Mac: the iPad on its side with the discussion beside the list (task 2234).
# Needs a simulator build of the app and Maestro (simctl cannot turn the device). The app shows the invented stories of
# docs/play/demo (DemoWorld.swift). Writes store/ios/screenshots/ipad-13in, 2752x2064 RGB without alpha.
#
# usage: scripts/ipad-store-screenshots.sh [app]
set -euo pipefail
cd "$(dirname "$0")/.."
APP="${1:-build/dd/Build/Products/Debug-iphonesimulator/iosApp.app}"
OUT=store/ios/screenshots/ipad-13in
MAESTRO="${MAESTRO:-$(command -v maestro || echo "$HOME/.maestro/bin/maestro")}"
WORK="$(mktemp -d)"
UDID="$(xcrun simctl list devices available | grep 'iPad Pro 13-inch (M5) (' | head -1 | grep -oE '[0-9A-F]{8}-[0-9A-F-]{27}')"
cleanup() { xcrun simctl shutdown "$UDID" 2>/dev/null || true; [ -n "${KEEP_WORK:-}" ] && echo "kept $WORK" || rm -rf "$WORK"; }
trap cleanup EXIT
xcrun simctl boot "$UDID" 2>/dev/null || true
xcrun simctl bootstatus "$UDID" -b > /dev/null
xcrun simctl status_bar "$UDID" override --time "9:41" --batteryState charged --batteryLevel 100 --wifiBars 3
xcrun simctl uninstall "$UDID" com.code7.techupdates > /dev/null 2>&1 || true
xcrun simctl install "$UDID" "$APP"
STARTED="$(date '+%Y-%m-%d %H:%M:%S')"
for look in light dark; do
  # The look can fail to change while the app is open.
  xcrun simctl terminate "$UDID" com.code7.techupdates 2>/dev/null || true
  xcrun simctl ui "$UDID" appearance "$look"
  sleep 5
  echo "appearance: $(xcrun simctl ui "$UDID" appearance)"
  "$MAESTRO" --device "$UDID" test -e DEMO="$PWD/docs/play/demo" -e PREFIX="$look-" --debug-output "$WORK/$look" \
    .maestro/store/ipad.yaml < /dev/null
done
xcrun simctl ui "$UDID" appearance light
xcrun simctl spawn "$UDID" log show --start "$STARTED" --predicate 'process == "iosApp"' --style compact > "$WORK/app.log"
if ! grep -q "DemoWorld seeded" "$WORK/app.log" || grep "DemoWorld violation" "$WORK/app.log"; then
  echo "FAIL: the invented stories were not on, or the app asked for something else" >&2
  exit 1
fi
rm -rf "$OUT" && mkdir -p "$OUT"
take() { # screenshot name, output name
  local file
  file="$(find "$WORK" . -path ./build -prune -o -name "$1.png" -print | head -1)"
  [ -n "$file" ] || { echo "FAIL: no $1.png" >&2; exit 1; }
  # Maestro saves the picture in the iPad's upright frame.
  if [ "$(sips -g pixelWidth "$file" | awk '/pixelWidth/ {print $2}')" = 2064 ]; then sips -r 270 "$file" > /dev/null; fi
  swift scripts/flatten-png.swift "$file" "$OUT/$2.png"
  [ "$(sips -g pixelWidth -g pixelHeight "$OUT/$2.png" | awk '/pixel/ {printf "%s ", $2}')" = "2752 2064 " ] ||
    { echo "FAIL: $2 has the wrong size" >&2; exit 1; }
}
take light-news-discussion 01-news-discussion
take light-reader 02-reader
take light-library 03-library
take dark-news-discussion 04-dark
take light-topics 05-topics
if cmp -s "$OUT/01-news-discussion.png" "$OUT/04-dark.png"; then echo "FAIL: 04-dark is not dark" >&2; exit 1; fi
ls "$OUT"
