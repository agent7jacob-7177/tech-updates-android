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
# This runner's own simulator, so a device in use by something else is never touched.
# shellcheck source=scripts/ios-sim.sh
. scripts/ios-sim.sh
UDID="$(ios_sim_reuse tu "iPad Pro 13-inch (M5)")" || { echo "FAIL: no iPad Pro 13-inch (M5) simulator" >&2; exit 1; }
cleanup() { ios_sim_release "$UDID"; [ -n "${KEEP_WORK:-}" ] && echo "kept $WORK" || rm -rf "$WORK"; }
trap cleanup EXIT
boot() { xcrun simctl boot "$UDID" 2>/dev/null || true; xcrun simctl bootstatus "$UDID" -b > /dev/null; }
boot
xcrun simctl uninstall "$UDID" com.code7.techupdates > /dev/null 2>&1 || true
xcrun simctl install "$UDID" "$APP"
for look in light dark; do
  # Apps see a new look only after a restart of the simulator.
  xcrun simctl ui "$UDID" appearance "$look"
  xcrun simctl shutdown "$UDID"
  boot
  xcrun simctl status_bar "$UDID" override --time "9:41" --batteryState charged --batteryLevel 100 --wifiBars 3
  echo "appearance: $(xcrun simctl ui "$UDID" appearance)"
  started="$(date '+%Y-%m-%d %H:%M:%S')"
  "$MAESTRO" --device "$UDID" test -e DEMO="$PWD/docs/play/demo" -e PREFIX="$look-" --debug-output "$WORK/$look" \
    .maestro/store/ipad.yaml < /dev/null
  xcrun simctl spawn "$UDID" log show --start "$started" --predicate 'process == "iosApp"' --style compact > "$WORK/$look.log"
  if ! grep -q "DemoWorld seeded" "$WORK/$look.log" || grep "DemoWorld violation" "$WORK/$look.log"; then
    echo "FAIL: the invented stories were not on, or the app asked for something else" >&2
    exit 1
  fi
done
xcrun simctl ui "$UDID" appearance light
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
# Mean brightness, 0 to 255: the light pictures are above 200, the dark one is near 30.
brightness() {
  sips -z 32 32 -s format bmp "$1" --out "$WORK/small.bmp" > /dev/null
  python3 -c 'import sys
d = open(sys.argv[1], "rb").read()
p = d[int.from_bytes(d[10:14], "little"):]
print(sum(p) // len(p))' "$WORK/small.bmp"
}
light="$(brightness "$OUT/01-news-discussion.png")"
dark="$(brightness "$OUT/04-dark.png")"
echo "brightness: light $light, dark $dark"
[ "$light" -gt 150 ] || { echo "FAIL: 01-news-discussion is not light" >&2; exit 1; }
[ "$dark" -lt 100 ] || { echo "FAIL: 04-dark is not dark" >&2; exit 1; }
ls "$OUT"
