#!/bin/sh
# Saves what tools/restore.sh needs to put the tablet back: the packages installed and disabled
# for the current user, the Home app, and the settings this project changes.
# Usage: tools/backup.sh            (writes backup/<date>/ and prints its path)
set -eu
cd "$(dirname "$0")/.."
adb get-state >/dev/null || { echo "No tablet found: enable USB debugging and run 'adb devices'"; exit 1; }

U=$(adb shell am get-current-user | tr -d '\r')
DIR="backup/$(date +%Y%m%d-%H%M%S)"
mkdir -p "$DIR"
echo "$U" > "$DIR/user.txt"
adb shell pm list packages --user "$U" | tr -d '\r' | sed 's/^package://' | sort > "$DIR/packages.txt"
adb shell pm list packages -d --user "$U" | tr -d '\r' | sed 's/^package://' | sort > "$DIR/disabled.txt"
adb shell cmd role get-role-holders --user "$U" android.app.role.HOME | tr -d '\r' > "$DIR/home.txt"
adb shell settings list global | tr -d '\r' > "$DIR/settings-global.txt"
adb shell settings --user "$U" list secure | tr -d '\r' > "$DIR/settings-secure.txt"
adb shell getprop | tr -d '\r' > "$DIR/getprop.txt"
[ -s "$DIR/packages.txt" ] || { echo "Backup failed: empty package list"; exit 1; }
echo "$DIR"
