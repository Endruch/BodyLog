#!/bin/bash
set -euo pipefail
ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
P=io.github.endruch.bodylog
EXT=/sdcard/Android/data/$P/files
DIR="$2"
case "$1" in
  backup)
    mkdir -p "$DIR/databases" "$DIR/shared_prefs" "$DIR/external"
    $ADB shell am force-stop $P
    for f in gymlog_database gymlog_database-shm gymlog_database-wal; do
      $ADB exec-out run-as $P cat databases/$f > "$DIR/databases/$f" || true
    done
    $ADB exec-out run-as $P cat shared_prefs/user_prefs.xml > "$DIR/shared_prefs/user_prefs.xml" || true
    $ADB pull $EXT/. "$DIR/external" >/dev/null
    python3 -I - "$DIR/databases" <<'PY'
import sqlite3, sys, shutil, os
d = sys.argv[1]; out = os.path.join(d, "merged.db")
src = sqlite3.connect(os.path.join(d, "gymlog_database")); dst = sqlite3.connect(out)
src.backup(dst); dst.close(); src.close()
c = sqlite3.connect(out)
print({t: c.execute(f"select count(*) from {t}").fetchone()[0] for t in ["exercises", "workouts", "workout_sessions", "scheduled_workouts", "body_entries"]}, "version", c.execute("pragma user_version").fetchone()[0])
PY
    ;;
  restore)
    $ADB shell am start -n $P/com.gymlog.app.MainActivity >/dev/null; sleep 3
    $ADB shell "rm -rf $EXT/images $EXT/photos $EXT/restore"
    $ADB shell am broadcast -n $P/com.gymlog.app.admin.AdminReceiver --es cmd list >/dev/null; sleep 1
    $ADB push "$DIR/databases/merged.db" $EXT/restore/gymlog_database >/dev/null
    [[ -s "$DIR/shared_prefs/user_prefs.xml" ]] && $ADB push "$DIR/shared_prefs/user_prefs.xml" $EXT/restore/ >/dev/null
    for sub in images photos; do
      [[ -d "$DIR/external/$sub" ]] && [[ -n "$(ls -A "$DIR/external/$sub")" ]] && $ADB push "$DIR/external/$sub/." $EXT/$sub/ >/dev/null
    done
    $ADB shell am broadcast -n $P/com.gymlog.app.admin.AdminReceiver --es cmd restore_db >/dev/null
    sleep 2; $ADB shell cat $EXT/admin_result.json; echo
    ;;
esac
