#!/bin/sh
# Puts the tablet back to how tools/backup.sh found it: reinstalls (for this user) every package
# removed since, re-enables every package disabled since, restores the Home app and the settings
# this project changes. Gestures itself stays installed; uninstall it with `adb uninstall app.gestos`.
# Usage: tools/restore.sh backup/<date>        DRY_RUN=1 prints the commands instead.
set -eu
cd "$(dirname "$0")/.."
DIR="${1:?usage: tools/restore.sh backup/<date>}"
[ -s "$DIR/packages.txt" ] || { echo "No backup in $DIR"; exit 1; }
adb get-state >/dev/null || { echo "No tablet found"; exit 1; }
U=$(cat "$DIR/user.txt")
A="adb shell"; [ -n "${DRY_RUN:-}" ] && A="echo adb shell"   # for the commands that change things

# The Fire launcher first: it draws the navigation, so this brings Back/Home back early.
$A pm enable --user "$U" com.amazon.firelauncher || true

NOW=$(adb shell pm list packages --user "$U" | tr -d '\r' | sed 's/^package://')
for p in $(cat "$DIR/packages.txt"); do
    echo "$NOW" | grep -qx "$p" || $A cmd package install-existing --user "$U" "$p"
done
for p in $(adb shell pm list packages -d --user "$U" | tr -d '\r' | sed 's/^package://'); do
    grep -qx "$p" "$DIR/disabled.txt" || $A pm enable --user "$U" "$p"
done

HOME_APP=$(head -n1 "$DIR/home.txt")
[ -n "$HOME_APP" ] && $A cmd role add-role-holder --user "$U" android.app.role.HOME "$HOME_APP"

# Only the settings this project touches; the rest were never changed.
restore() { # namespace key file [user]
    v=$(grep "^$2=" "$3" | head -n1 | cut -d= -f2-)
    if [ -n "$v" ]; then $A settings ${4:+--user $4} put "$1" "$2" "$v"
    else $A settings ${4:+--user $4} delete "$1" "$2"; fi
}
for k in LOCKSCREEN_AD_ENABLED com.amazon.systemui.kso.mode window_animation_scale \
         transition_animation_scale animator_duration_scale; do
    restore global "$k" "$DIR/settings-global.txt"
done
restore secure enabled_accessibility_services "$DIR/settings-secure.txt" "$U"

echo "Restored from $DIR. Reboot the tablet to finish: adb reboot"
