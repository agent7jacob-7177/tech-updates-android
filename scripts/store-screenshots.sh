#!/usr/bin/env bash
# Phone screenshots of the Play listing (task 2110): builds and installs the app and its test APK, runs the
# androidTest class StoreScreenshots (invented stories and generated pictures, see docs/play/README.md) on a
# running emulator or device and writes docs/play/screenshots/phone/ and its entries in CHECK.txt.
#
# Usage: scripts/store-screenshots.sh [adb-serial]
# The device is put at 1080x1920 at 440 dpi (what the files in docs/play/screenshots/phone use) with the
# status bar in demo mode (12:00, full battery and Wi-Fi, no notifications); everything is reset on exit.
set -euo pipefail

SERIAL="${1:-}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export PATH="$SDK/platform-tools:$PATH"
PKG=com.code7.techupdates
OUT_DIR="$ROOT/docs/play/screenshots/phone"
CHECK="$ROOT/docs/play/screenshots/CHECK.txt"
WIDTH=1080
HEIGHT=1920
DENSITY=440
SHOTS="01-news-top 02-reader 03-discussion 04-search 05-for-you"

adb_() { if [ -n "$SERIAL" ]; then adb -s "$SERIAL" "$@"; else adb "$@"; fi; }
sh_() { adb_ shell "$@"; }
demo() { sh_ am broadcast -a com.android.systemui.demo "$@" >/dev/null; }

cleanup() {
  set +e
  demo -e command exit
  sh_ settings put global sysui_demo_allowed 0
  sh_ wm size reset
  sh_ wm density reset
  rm -rf "$WORK"
}
WORK="$(mktemp -d)"
trap cleanup EXIT

cd "$ROOT"
echo "== Build"
./gradlew --no-daemon --max-workers=4 -Dorg.gradle.jvmargs=-Xmx3g :app:assembleDebug :app:assembleDebugAndroidTest
APP_APK=app/build/outputs/apk/debug/app-debug.apk
TEST_APK=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

echo "== Install"
adb_ wait-for-device
# A copy signed with another key (a release build, a CI build) must go first.
adb_ install -r -t "$APP_APK" || { adb_ uninstall "$PKG" || true; adb_ install -t "$APP_APK"; }
adb_ install -r -t "$TEST_APK" || { adb_ uninstall "$PKG.test" || true; adb_ install -t "$TEST_APK"; }

echo "== Device"
sh_ wm size "${WIDTH}x${HEIGHT}"
sh_ wm density "$DENSITY"
sh_ settings put global sysui_demo_allowed 1
demo -e command enter
demo -e command clock -e hhmm 1200
demo -e command battery -e level 100 -e plugged false
demo -e command network -e wifi show -e level 4 -e fully true
demo -e command network -e mobile hide
demo -e command notifications -e visible false
sh_ rm -rf "/sdcard/Android/data/$PKG/files/store-screenshots"

echo "== Run"
RESULT="$WORK/instrument.txt"
adb_ shell am instrument -w -r -e storeScreenshots true -e class "$PKG.ui.StoreScreenshots" \
  "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee "$RESULT" || true; cp "$RESULT" /tmp/instrument-last.txt

echo "== Pull"
adb_ pull "/sdcard/Android/data/$PKG/files/store-screenshots/." "$WORK/png" || true
if ! grep -q '^OK (5 tests)' "$RESULT"; then
  # Pictures the test saved when it gave up (failed-*.png), for a look
  mkdir -p /tmp/store-screenshots-failed && cp "$WORK"/png/*.png /tmp/store-screenshots-failed/ 2>/dev/null || true
  echo "StoreScreenshots did not pass all 5 tests (any pictures it saved are in /tmp/store-screenshots-failed)" >&2
  exit 1
fi
mkdir -p "$OUT_DIR"
python3 - "$WORK/png" "$OUT_DIR" "$CHECK" "$WIDTH" "$HEIGHT" $SHOTS <<'PY'
import pathlib
import re
import sys

from PIL import Image

src, out, check, width, height, *names = sys.argv[1:]
width, height = int(width), int(height)
lines = []
for name in names:
    image = Image.open(pathlib.Path(src) / (name + ".png"))
    if image.size != (width, height):
        raise SystemExit(f"{name}: {image.size}, expected {width}x{height}")
    rgb = image.convert("RGB")  # 24-bit, no alpha channel
    rgb.save(pathlib.Path(out) / (name + ".png"), optimize=True)
    lines.append(f"phone/{name}.png  {width}x{height}  mode=RGB  OK  screen: {name[3:].replace('-', ' ')}")

text = pathlib.Path(check).read_text().splitlines()
kept = [line for line in text if not line.startswith("phone/") and not line.startswith("phone/ ")]
kept = [line for line in kept if "invented" not in line]
head = [line for line in kept if not re.match(r"^(tablet\d+)/", line)]
tail = [line for line in kept if re.match(r"^(tablet\d+)/", line)]
note = (
    "phone/: the stories, sites, article, comments and pictures are invented (stories) and generated (pictures); "
    "no real story, site, person or favicon. Made by scripts/store-screenshots.sh (docs/play/README.md)."
)
pathlib.Path(check).write_text("\n".join(head + [note] + lines + tail) + "\n")
PY
echo "== Done: $OUT_DIR"
