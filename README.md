# CleanYourTablet

**English** · [Español](README.es.md)

**Your Alexa tablet, minus the Alexa launcher.**

Swap the ad-filled Alexa launcher on an Amazon Alexa tablet for the launcher you like, keep
iPad-style gesture navigation with the small **Gestures** app, and strip out the Amazon apps you
never use. No root, nothing permanent, and a one-line restore.

Not affiliated with Amazon.

## Start here

| You have | Go to |
|---|---|
| **A computer with a coding assistant** (Claude Code, Codex, Gemini CLI…) | [Quick start](#quick-start): the assistant does the work, you answer its questions. |
| **A computer, no assistant** | [Doing it by hand](#doing-it-by-hand): the same steps as commands. |
| **Only want the gestures** | [Install Gestures](#install-gestures). |

[How it works](#how-it-works) · [Quick start](#quick-start) · [What you get](#what-you-get) ·
[Supported tablets](#supported-tablets) · [Doing it by hand](#doing-it-by-hand) ·
[Restoring](#restoring-your-tablet) · [Gestures](#gestures) · [Questions](#questions-people-ask) ·
[Building](#building-from-source)

## How it works

Alexa tablets have the same debug bridge (adb) as any Android device. Turn on USB debugging once
and the rest is standard Android tooling:

| Step | What happens |
|---|---|
| **Back up** | The installed and disabled packages, the Home app and settings, with `tools/backup.sh`. |
| **New launcher** | Lawnchair (or another one) installed and made the Home app. |
| **Gestures** | Installed and enabled first: on Alexa tablets the Alexa launcher draws the navigation, so it has to be replaced before the launcher goes. |
| **Disable** | The Alexa launcher, with `pm disable-user`. |
| **Clean up** | The lock-screen ads and the Amazon apps you tick, removed for your user only. |

Removing an app for your user leaves the system copy in place, so `tools/restore.sh` can bring back
every step.

## Quick start

| Where | What to do |
|---|---|
| **1. On the tablet** | Settings → Device Options → About Fire Tablet → tap **Serial number** seven times → back → Developer Options → **USB debugging** on. Plug it into the computer and keep it unlocked. |
| **2. On your computer** | `git clone https://github.com/branigan/cleanyourtablet`, open that folder in your assistant, paste [`PROMPT.md`](PROMPT.md) and fill in your tablet model. |
| **3. Follow along** | Accept "Allow USB debugging?" on the tablet, then answer the assistant: which launcher, which apps to remove, whether to turn off the lock-screen ads. |

The computer needs [adb](https://developer.android.com/tools/releases/platform-tools). To build
Gestures it also needs a JDK 17+ and the Android SDK (platform 36, build-tools 36.0.0). Without
those, download `gestos.apk` from the [releases](https://github.com/branigan/cleanyourtablet/releases)
and tell the assistant where it is.

Cloning matters: the assistant reuses `tools/backup.sh`, `tools/install-gestures.sh` and
`tools/restore.sh` instead of writing its own, and that is where the backup and the safe
accessibility-list handling live.

## What you get

- **Your launcher as Home,** with the Alexa launcher out of memory. On the test tablet it alone took
  about 235 MB of 3 GB.
- **iPad-style gestures** on a thin bottom strip:

  | Gesture | Does |
  |---|---|
  | Swipe up | Home |
  | Swipe up and rest a moment | Recent apps: a row of cards with a picture of each. Swipe a card up to remove it, hold it for App info |
  | Swipe left to right | Previous app, the current one slides off to the right |
  | Swipe right to left | Next app, slides off to the left |

  The pill on the strip follows your finger and turns blue when releasing will open recent apps.
  Recent apps also shows the free RAM ("Free RAM: 758 MB of 3.4 GB"), in red below 400 MB: time to
  force-stop a heavy app.
- **No lock-screen ads,** and your own lock-screen wallpaper back.
- **No Amazon apps you did not ask for:** Prime Video, Music, Audible, Shopping, Alexa, Kids… only
  the ones you tick.
- **A lighter keyboard, if you want it:** [HeliBoard](https://github.com/HeliBorg/HeliBoard), open
  source with Spanish and 17 other dictionaries built in. On the test tablet it used about 75 MB
  against 167 MB for the Amazon keyboard.

## Supported tablets

Gestures needs **Android 14 or newer** (API 34). Check yours with
`adb shell getprop ro.build.version.sdk` (34 or higher).

| Tablet | Status |
|---|---|
| Fire HD 8, codename ATROWI (Fire OS on Android 16) | Tested: everything works. |
| Other Alexa tablets on Android 14+ | Should work. Please open an issue with what you found. |
| Alexa tablets on Fire OS 7 or 8 (Android 9 or 11) | The launcher and clean-up steps work. Gestures does not install. |

## Doing it by hand

[docs/fire-tablet-setup.md](docs/fire-tablet-setup.md) has every step as commands, each with its
undo. In short:

```sh
tools/backup.sh                                   # 1. back up, keep the folder it prints
U=$(adb shell am get-current-user | tr -d '\r')   #    the user apps run as (often 10)
adb install --user "$U" Lawnchair.apk             # 2. a launcher, made Home
adb shell cmd role add-role-holder --user "$U" android.app.role.HOME app.lawnchair
./build.sh && tools/install-gestures.sh           # 3. Gestures, before the next step
adb shell pm disable-user --user "$U" com.amazon.firelauncher   # 4. once Gestures works
```

Optional, a lighter keyboard (HeliBoard's `-release.apk` from its
[releases](https://github.com/HeliBorg/HeliBoard/releases)):

```sh
adb install --user "$U" HeliBoard_<version>-release.apk
adb shell ime enable --user "$U" helium314.keyboard/.latin.LatinIME
adb shell ime set --user "$U" helium314.keyboard/.latin.LatinIME
adb shell pm disable-user --user "$U" com.amazon.firekeyboard   # after typing works
```

## Restoring your tablet

```sh
DRY_RUN=1 tools/restore.sh backup/<date>   # see what it would do
tools/restore.sh backup/<date>             # do it
adb reboot
```

It re-enables the Alexa launcher, reinstalls every app removed since the backup, restores the Home
app, the lock-screen ad flags, the animation speeds and your accessibility services. Gestures
stays installed: `adb uninstall app.gestos` removes it.

No backup? `adb shell pm enable --user <U> com.amazon.firelauncher` brings the navigation back, and
`adb shell cmd package install-existing --user <U> <package>` brings back any removed app. A
factory reset restores everything.

Switched keyboards? `adb shell pm enable --user <U> com.amazon.firekeyboard`, then pick it in
Settings → System → Languages & input (`restore.sh` does not touch the keyboard).

## Gestures

### Install Gestures

On its own, without the rest of the clean-up:

```sh
./build.sh                      # or download gestos.apk from the releases
tools/install-gestures.sh       # installs it and enables the accessibility service
```

Or by hand: `adb install gestos.apk`, then Settings → Accessibility → Gestures → on. The strip is
hidden on the lock screen, so it never gets in the way of unlocking.

### Settings

Settings → Accessibility → Gestures → **Settings** (there is no app icon). Changes apply at once.
The app follows the tablet's language: English, or Spanish (where it is called **Gestos**).

| Setting | Range | Default |
|---|---|---|
| Bottom strip height | 10–40 dp | 18 dp |
| Shortest swipe that counts | 20–120 dp | 40 dp |
| Rest before lifting to open recent apps | 50–600 ms | 100 ms |
| Time to keep walking back through apps | 1–6 s | 3 s |
| App switch slide duration | 100–600 ms | 250 ms |

### Privacy

- **App history:** Gestures keeps the package names of your last 15 apps on the tablet, excluded
  from cloud backups.
- **Screenshots:** leaving an app with a gesture captures the screen. Android ignores custom
  animations between apps from non-system apps, so the capture fakes the slide and becomes the
  app's picture in recent apps. The pictures stay in memory only: never written to disk, never
  sent, gone after a restart.
- **Notifications:** only one, when a Fire OS update has switched the Alexa launcher back on.
- **RAM:** recent apps shows the total free memory only. Android does not let apps see how much
  memory other apps use.
- **No reading, no internet:** it never reads other apps' text or layout
  (`canRetrieveWindowContent="false"`) and has no internet permission.

## Questions people ask

**Why not just use the launcher's own gestures?**
On Alexa tablets the system hands gesture navigation and the recent-apps screen to the Alexa
launcher. A third-party launcher cannot take that role without root, so disabling the Alexa
launcher leaves you with no navigation. Gestures fills that gap.

**Is this the real recent-apps screen?**
No. That one needs a system app. Gestures shows the apps it saw you open, newest first, with a
picture of each one you left with a gesture and the icon for the rest.

**Does swiping a card away close the app?**
It removes the app from the list and from the side swipes. Since Android 14 only the system may
stop another app, so the app itself stays in memory until Android needs the room. To really close
a stuck or heavy app, hold its card: that opens its App info, with **Force stop**. The free RAM
line goes up the next time you open recent apps.

**Can it show how much RAM each app uses?**
No. Since Android 10 an app only sees its own memory use. Recent apps shows the total free RAM;
`adb shell dumpsys meminfo` on a computer lists every app.

**Does the strip get in the way?**
It takes the touches in the bottom 18 dp, even in full-screen apps. Make it thinner in the
settings.

**The bar is gone after an update.**
Run `tools/install-gestures.sh` again, or turn Gestures off and on in Settings → Accessibility.

**"Restricted setting" when I enable it.**
Settings → Apps → Gestures → ⋮ → Allow restricted settings. That happens when the APK came from a
browser or file manager rather than adb.

**Will a Fire OS update undo it?**
It can re-enable the Alexa launcher or the Amazon keyboard, or bring apps back. Gestures posts a
notification with the command when the launcher is on again (apps cannot disable it themselves).
Run the steps again. The backup from the first run still restores the original state.

## Building from source

Requirements: JDK 17+ and the Android SDK with **platform 36** and **build-tools 36.0.0**
(`sdkmanager "platforms;android-36" "build-tools;36.0.0"`). No Gradle.

```sh
./build.sh                          # runs the tests, then builds and signs gestos.apk
ANDROID_HOME=/path/to/sdk BUILD_TOOLS=36.0.1 ./build.sh
```

The APK is signed with your debug key (`~/.android/debug.keystore`, created if missing; set
`KEYSTORE=` for another). Updates need the same key, or uninstall first.

The app's texts are in `res/values/strings.xml` (English) and `res/values-es/strings.xml`
(Spanish). For another language, copy that file to `res/values-<code>/` and translate it.

| Path | What it is |
|---|---|
| `PROMPT.md` | The prompt for coding assistants |
| `AGENTS.md` | Rules for coding agents working here |
| `src/app/gestos/` | The Gestures app: service, gesture logic, settings |
| `res/values*/strings.xml` | The app's texts, one file per language |
| `test/GesturesTest.java` | Tests run by `build.sh` before packaging |
| `tools/` | `backup.sh`, `restore.sh`, `install-gestures.sh` |
| `docs/fire-tablet-setup.md` | The whole setup by hand |

## License

MIT, see [LICENSE](LICENSE).
