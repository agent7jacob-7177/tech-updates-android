#!/usr/bin/env bash
# Upgrade check on an Android emulator: install the old build, save, read and learn from a few stories, install
# the new build over it and check that Read later, Read, For you and, from a build with Sources, the stored choices
# are intact and nothing crashed.
# Usage: scripts/upgrade-check.sh <old.apk> <new.apk> [--device <id>]
# Both APKs must be debug builds signed with the same key (build them on one machine). UNINSTALLS the app first.
# Env: MAESTRO (maestro binary), OUT_DIR (default build/upgrade)
set -euo pipefail

usage() { echo "Usage: $0 <old.apk> <new.apk> [--device <id>]" >&2; exit 2; }
[ $# -ge 2 ] || usage
OLD=$(realpath "$1") NEW=$(realpath "$2")
shift 2
DEVICE=
if [ $# -gt 0 ]; then
  [ $# -eq 2 ] && [ "$1" = --device ] || usage
  DEVICE=$2
fi

cd "$(dirname "$0")/.."
PKG=com.code7.techupdates
OUT_DIR=${OUT_DIR:-build/upgrade}
MAESTRO=${MAESTRO:-$(command -v maestro || echo "$HOME/.maestro/bin/maestro")}
export MAESTRO_DISABLE_UPDATE_CHECK=true
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/before" "$OUT_DIR/after"

run_adb() { adb ${DEVICE:+-s "$DEVICE"} "$@"; }
flow() {
  sleep 8 # the last Maestro session is still closing and takes adb offline for a moment
  "$MAESTRO" ${DEVICE:+--device "$DEVICE"} test "$@" --debug-output "$OUT_DIR/maestro"
}
pull_database() {
  local name
  run_adb shell am force-stop $PKG
  for name in tech-updates.db tech-updates.db-wal; do
    run_adb exec-out run-as $PKG cat "databases/$name" > "$1/$name"
  done
}

run_adb uninstall $PKG > /dev/null 2>&1 || true
run_adb install "$OLD" > /dev/null
flow scripts/upgrade/seed.yaml
pull_database "$OUT_DIR/before"

# The titles the old build stored, escaped because Maestro reads text selectors as regular expressions.
titles=$(python3 -I - "$OUT_DIR/before/tech-updates.db" <<'PY'
import re, sqlite3, sys
db = sqlite3.connect(sys.argv[1])
for table in ("read_later", "read_history"):
    print(re.sub(r"([.*+?^$(){}|\[\]\\])", r"\\\1", db.execute(f"SELECT title FROM {table}").fetchone()[0]))
PY
)
LATER=$(sed -n 1p <<< "$titles")
READ=$(sed -n 2p <<< "$titles")

run_adb logcat -c -b crash
run_adb install -r "$NEW" > /dev/null
flow -e LATER="$LATER" -e READ="$READ" scripts/upgrade/verify.yaml
crashes=$(run_adb logcat -d -b crash | grep -A20 "Process: $PKG" || true)
if [ -n "$crashes" ]; then
  echo "FAIL: the app crashed after the upgrade:"
  echo "$crashes"
  exit 1
fi
pull_database "$OUT_DIR/after"

# Every row the old build wrote is still there, unchanged in the columns it had.
python3 -I - "$OUT_DIR/before/tech-updates.db" "$OUT_DIR/after/tech-updates.db" <<'PY'
import sqlite3, sys
before, after = (sqlite3.connect(path) for path in sys.argv[1:3])
versions = [db.execute("PRAGMA user_version").fetchone()[0] for db in (before, after)]
print(f"Database version {versions[0]} -> {versions[1]}")
ok = versions[1] > versions[0] or print("note: the version did not change")
tables = ["read_later", "read_history", "learner_events", "impressions"]
# A build with Sources (database 5) also has stored choices; refreshes may change the other columns of a site.
stored = {"sources": "id, name, feed_url, kind, enabled", "hidden_sites": "domain, hidden_at"}
if versions[0] >= 5:
    tables += list(stored)
for table in tables:
    columns = stored.get(table) or ", ".join(row[1] for row in before.execute(f"PRAGMA table_info({table})"))
    old = set(before.execute(f"SELECT {columns} FROM {table}"))
    new = set(after.execute(f"SELECT {columns} FROM {table}"))
    # Looking at For you again may add impressions and raise their counts.
    if table == "impressions":
        missing = {row[0] for row in before.execute("SELECT story_id FROM impressions")} - {
            row[0] for row in after.execute("SELECT story_id FROM impressions")
        }
    else:
        missing = old - new
    print(f"{table}: {len(old)} rows before, {len(new)} after, {len(missing)} lost or changed")
    if not old or missing:
        sys.exit(f"FAIL: {table}")
# The maker's blogs come once, switched on: a row, if there is one yet, is on and not removed.
blogs = after.execute("SELECT id, enabled, removed FROM sources WHERE id IN ('jacobbennyjohn', 'agent7')").fetchall()
print(f"maker's blogs stored after the upgrade: {sorted(blogs)}")
if any(not enabled or removed for _, enabled, removed in blogs):
    sys.exit("FAIL: a blog is off or removed")
PY
echo "OK: Read later, Read, For you and the stored choices are intact after the upgrade"
