# The prompt

Paste the part below the line into Claude Code (or another coding assistant with shell access) on a
computer with the Fire tablet plugged in over USB. Open the assistant in a clone of this repository
(`git clone https://github.com/branigan/cleanyourtablet`) so it can reuse `tools/` and build Gestures instead of writing its own.

Before you start, on the tablet: Settings → Device Options → About Fire Tablet → tap **Serial
number** seven times → back → Developer Options → **USB debugging** on. Keep the tablet unlocked
and on the charger.

The computer needs [adb](https://developer.android.com/tools/releases/platform-tools). To build
Gestures it also needs a JDK 17+ and the Android SDK with platform 36 and build-tools 36.0.0;
without them, download `gestos.apk` from this repository's releases page and tell the assistant
where it is.

---

I want to replace the Fire launcher on my Amazon Fire tablet with another launcher, keep gesture
navigation working with this repo's Gestures app, and remove the Amazon apps and lock-screen ads I
don't want. My tablet is: <MODEL, e.g. Fire HD 8 (2024)>. Work on the real device over adb, one
step at a time, and check each step with a screenshot pulled from the tablet
(`adb exec-out screencap -p > shots/NN.png`, then look at it). Ask me before anything that depends
on my preferences. Use the scripts in `tools/` rather than writing new ones. If they are not in your
working folder, clone this repository first and work from there.

Connect
- Run `adb devices`. Tell me when to accept "Allow USB debugging?" on the tablet.
- Read the model and Android version: `getprop ro.product.model`, `getprop ro.build.version.sdk`.
  Gestures needs SDK 34 or newer. If it is lower, stop and tell me: do not lower `minSdk` or hand
  me an APK built elsewhere.
- Find the user apps run as: `U=$(adb shell am get-current-user | tr -d '\r')`. On tablets with
  profiles it is often 10, not 0. Pass `--user $U` to every `pm`, `cmd package`, `cmd role` and
  secure `settings` command. Without it, the commands change a user nobody sees.

Back up first
- Run `tools/backup.sh` and keep the folder it prints. `tools/restore.sh <that folder>` undoes
  everything below. Show me the restore command before you change anything.

Install a launcher
- Ask me which launcher I want. Default to Lawnchair, from its GitHub releases
  (https://github.com/LawnchairLauncher/lawnchair/releases): Play Store builds of many launchers
  say "not compatible" on Fire tablets. Download the APK, `adb install --user $U`, then make it Home
  with `adb shell cmd role add-role-holder --user $U android.app.role.HOME <package>`.
- Press Home (`adb shell input keyevent KEYCODE_HOME`), take a screenshot and check that the new
  launcher is in front.

Install Gestures before you disable the Fire launcher
- On large-screen Fire tablets the Fire launcher draws both gesture navigation and the 3-button
  bar. Disable it first and the tablet is left with no Back, Home or app switching.
- Build with `./build.sh` (it runs the tests first), or use the APK I gave you. Install and enable
  it with `tools/install-gestures.sh [apk]`. Never write `enabled_accessibility_services` by hand
  with only Gestures in it: that replaces the list and switches off my other accessibility apps.
  The script appends to it.
- Check that the strip works: open an app, then
  `adb shell input swipe 400 <bottom-5> 400 <bottom-400> 150` (use the real screen height from
  `wm size`) must bring the launcher to the front. The strip is hidden while the lock screen is
  showing, so unlock first.
- If the tablet runs Android's Restricted settings and refuses to enable it, tell me to go to
  Settings → Apps → Gestures → ⋮ → Allow restricted settings.

Disable the Fire launcher
- Only once the new launcher is Home and the Gestures swipe works:
  `adb shell pm disable-user --user $U com.amazon.firelauncher`. Fire OS keeps restarting it in the
  background otherwise.
- Check again that Home and the swipe still work. If navigation breaks, re-enable it at once with
  `pm enable --user $U com.amazon.firelauncher` and reboot: SystemUI only picks the change up after
  a reboot.

Lock-screen ads
- Ask me first. Then `settings put global LOCKSCREEN_AD_ENABLED 0`,
  `settings put global com.amazon.systemui.kso.mode 0`, and remove the ad provider with
  `pm uninstall --user $U com.amazon.kindle.kso`. With either flag left at 1, Fire OS forces its
  own lock screen and greys out the lock-screen wallpaper option.

Remove apps
- List the packages (`pm list packages --user $U`) and show me, as one checklist, the Amazon and
  preinstalled apps I could remove: Prime Video, Music, Audible, Shopping, Photos, Alexa, Kids,
  Silk, Kindle and the like (`docs/fire-tablet-setup.md` has the list that worked on a Fire HD 8).
  Remove only what I tick, with `pm uninstall --user $U <package>`, one package per shell call.
  This removes it for my user only. `cmd package install-existing --user $U <package>` brings it
  back, and so does `tools/restore.sh`.
- Never remove: anything `com.android.*` or `android`, Google Play services (`com.google.android.gms`),
  `com.amazon.kindle.otter.*` and `com.amazon.kindle.magpie` (system), the keyboard
  (`com.amazon.firekeyboard`) unless I installed another one, the Settings app, SystemUI, or the
  package installer. When a name says nothing, read `dumpsys package <name>` and ask me.
- Silk is the only browser on a stock tablet: check that I have another one before removing it.
  Removing Google Photos breaks "choose a photo" in the wallpaper picker; tell me that if I tick it.
- Screenshot after each few removals.

Finish
- Ask me whether to set the animation scales (`window_animation_scale`,
  `transition_animation_scale`, `animator_duration_scale`) to 0.5 for a snappier feel.
- Reboot (`adb reboot`), wait for it, and check with a screenshot that the launcher comes back and
  the Gestures strip works.
- Give me a short summary: what you removed, the backup folder and its restore command, and how to
  open Gestures' settings (Settings → Accessibility → Gestures → Settings). Remind me that I can
  switch USB debugging off now.
