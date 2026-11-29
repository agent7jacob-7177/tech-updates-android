#!/usr/bin/env bash
# Launch the app APK on its own (no test APK in the process) and fail if it crashes
# during background startup work. Instrumented tests can't catch this: the test APK
# shares the app's process and classpath, so it can mask classes missing from the app
# (e.g. ListenableFuture, needed by ProfileInstaller ~5 s after launch).
#
# usage: scripts/launch-smoke.sh [apk] [seconds]
set -euo pipefail

APK="${1:-app/build/outputs/apk/debug/app-debug.apk}"
SECONDS_ALIVE="${2:-15}"
PKG="com.code7.techupdates"
ADB="${ADB:-adb}"

"$ADB" uninstall "$PKG" >/dev/null 2>&1 || true
"$ADB" install -r "$APK" >/dev/null
"$ADB" logcat -c -b crash || true
"$ADB" shell am start -W -n "$PKG/.MainActivity" >/dev/null
sleep "$SECONDS_ALIVE"

crashes="$("$ADB" logcat -d -b crash | grep -A20 "Process: $PKG" || true)"
if [ -n "$crashes" ]; then
  echo "FAIL: $PKG crashed within ${SECONDS_ALIVE}s of launch:"
  echo "$crashes"
  exit 1
fi
if [ -z "$("$ADB" shell pidof "$PKG" | tr -d '\r')" ]; then
  echo "FAIL: $PKG is not running ${SECONDS_ALIVE}s after launch"
  exit 1
fi
echo "OK: $PKG still running ${SECONDS_ALIVE}s after launch, no crashes"
