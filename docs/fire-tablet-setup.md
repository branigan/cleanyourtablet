# Setting up a Fire tablet without the Fire launcher

Everything here works over adb, without root, and everything can be undone. Each step is
optional. They were done in this order on a Fire HD 8 (Fire OS on Android 16) with 3 GB of RAM,
where the Fire launcher alone used about 235 MB.

Read every command before you run it. Removing the wrong system package can break things that
are hard to fix without a factory reset.

## 0. Find your user

Fire tablets with profiles run apps as a secondary user, often 10 rather than 0. Every
`pm`, `cmd` and `settings` command below needs it:

```sh
U=$(adb shell am get-current-user | tr -d '\r'); echo "$U"
```

Run this line in each new terminal before the other commands.

Then back up, from the repository folder, and keep the folder it prints:

```sh
tools/backup.sh
```

`tools/restore.sh <that folder>` undoes every step below (`DRY_RUN=1` shows what it would do).

## 1. Install another launcher

The Play Store versions of many launchers say "not compatible" on Fire tablets. Get the APK
from the developer's site instead, for example
[Lawnchair from its GitHub releases](https://github.com/LawnchairLauncher/lawnchair/releases).

```sh
adb install --user "$U" Lawnchair.apk
adb shell cmd role add-role-holder --user "$U" android.app.role.HOME app.lawnchair
```

Use your launcher's package name if it is not Lawnchair (`adb shell pm list packages --user "$U"`).
You can also pick the default home app in Settings → Apps → Default apps.

## 2. Install Gestures, before you disable the Fire launcher

On large-screen Fire tablets **both** gesture navigation and the 3-button bar are drawn by the
Fire launcher. Disable it first and you are left with no Back, Home or app switching. Install
Gestures and check that the bottom strip works: see the [README](../README.md#install).

## 3. Disable the Fire launcher

```sh
adb shell pm disable-user --user "$U" com.amazon.firelauncher
```

Fire OS may need a reboot before everything settles.

**Undo:** `adb shell pm enable --user "$U" com.amazon.firelauncher`, then reboot. Do this too if
you ever turn Gestures off.

## 4. Lock-screen ads

The "special offers" lock screen comes back unless both flags are off. With them on, Fire OS
also greys out the option to change the lock-screen wallpaper.

```sh
adb shell settings put global LOCKSCREEN_AD_ENABLED 0
adb shell settings put global com.amazon.systemui.kso.mode 0
adb shell pm uninstall --user "$U" com.amazon.kindle.kso   # the ad provider itself
```

**Undo:** set both flags back to `1` and run
`adb shell cmd package install-existing --user "$U" com.amazon.kindle.kso`.

## 5. Remove apps you do not use

`pm uninstall --user` only removes an app for your user. The system copy stays, so nothing is
lost for good and a factory reset brings everything back.

```sh
adb shell pm uninstall --user "$U" <package>
```

**Undo:** `adb shell cmd package install-existing --user "$U" <package>`

Amazon apps removed on the test tablet without trouble:

| Package | App |
|---|---|
| `com.amazon.avod` | Prime Video |
| `com.amazon.mp3` | Amazon Music |
| `com.audible.application.kindle` | Audible |
| `com.amazon.windowshop` | Amazon Shopping |
| `com.amazon.clouddrive.photos` | Amazon Photos |
| `com.amazon.dee.app` | Alexa |
| `com.amazon.tablet.voiceassistant` | Alexa voice assistant |
| `com.amazon.alexa.calendar.app` | Alexa calendar |
| `com.amazon.tahoe`, `com.amazon.tahoe.grownups` | Amazon Kids / parent dashboard |
| `com.amazon.cloud9.kids` | Kids browser |
| `com.amazon.dags.tableteducation` | Tablet tips |
| `com.amazon.cloud9` | Silk browser (install another browser first) |
| `com.amazon.kindle` | Kindle |

Package names change between models: check yours with `adb shell pm list packages --user "$U" amazon`.
Leave alone anything you do not recognise, and in particular `com.amazon.kindle.otter.*` and
`com.amazon.kindle.magpie`, which belong to the system.

Google apps can go the same way if you installed them (YouTube, Maps, Photos, …). The Google
app (`com.google.android.googlequicksearchbox`) powers some launchers' search bars. Note that
the wallpaper picker's "choose a photo" may need Google Photos: restore it with
`install-existing` while you pick, then remove it again.

## 6. Faster animations (optional)

```sh
adb shell settings put global window_animation_scale 0.5
adb shell settings put global transition_animation_scale 0.5
adb shell settings put global animator_duration_scale 0.5
```

**Undo:** set them back to `1.0`.

## If something goes wrong

- **No home screen or navigation:** re-enable the Fire launcher (step 3, Undo) and reboot.
- **A missing app:** `adb shell cmd package install-existing --user "$U" <package>`.
- **Accessibility services:** when you change `enabled_accessibility_services` by hand, write
  the full list, separated by `:`. Writing a single service replaces the list and switches the
  others off. `tools/install-gestures.sh` does this for you.
- **Everything at once:** `tools/restore.sh backup/<date>`, then reboot.
