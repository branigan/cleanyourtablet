#!/bin/sh
# Installs gestos.apk on the tablet connected over adb and turns the Gestures accessibility
# service on for the user in front, keeping any other accessibility service already enabled.
# Usage: tools/install-gestures.sh [path/to/gestos.apk]
set -eu
cd "$(dirname "$0")/.."
APK="${1:-gestos.apk}"
SERVICE=app.gestos/app.gestos.GestureService

[ -f "$APK" ] || { echo "No $APK: run ./build.sh first or pass the APK path"; exit 1; }
adb get-state >/dev/null || { echo "No tablet found: enable USB debugging and run 'adb devices'"; exit 1; }

# Fire tablets with profiles run apps as a secondary user (often 10), not 0.
U=$(adb shell am get-current-user | tr -d '\r')
adb install -r --user "$U" "$APK"
# For the "Amazon launcher is on again" warning.
adb shell pm grant --user "$U" app.gestos android.permission.POST_NOTIFICATIONS

CUR=$(adb shell settings --user "$U" get secure enabled_accessibility_services | tr -d '\r')
# The other services, without Gestures: Android may write it short (app.gestos/.GestureService).
OFF=$(echo "$CUR" | tr ':' '\n' | grep -vx -e "$SERVICE" -e app.gestos/.GestureService -e null -e '' \
    | paste -sd: - || true)
NEW="${OFF:+$OFF:}$SERVICE"    # append, never replace

# Switch it off and on again: after an update Android sometimes leaves it unbound.
if [ -n "$OFF" ]; then
    adb shell settings --user "$U" put secure enabled_accessibility_services "$OFF"
else
    adb shell settings --user "$U" delete secure enabled_accessibility_services
fi
sleep 1
adb shell settings --user "$U" put secure enabled_accessibility_services "$NEW"
adb shell settings --user "$U" put secure accessibility_enabled 1

echo "Gestures installed and enabled for user $U."
echo "Enabled accessibility services: $NEW"
