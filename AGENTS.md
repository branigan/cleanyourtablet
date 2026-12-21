# AGENTS.md

Instructions for coding agents (Claude Code, Codex, Gemini CLI and others) working in this
repository. People should start with [README.md](README.md).

## First: which job are you doing?

| You were asked to | Do this |
|---|---|
| Set up a Fire tablet: new launcher, Gestures, remove Amazon apps | Follow [PROMPT.md](PROMPT.md) exactly, on the real tablet. Use `tools/` and `./build.sh`; do not write your own versions, and do not edit the repo's code or docs. |
| Change this repo: a fix, a feature, docs | Read on from [Repo map](#repo-map). |

### Setting up a tablet: the rules that are not negotiable

- **`--user $U` on every command.** `U=$(adb shell am get-current-user | tr -d '\r')`. Fire tablets
  with profiles run apps as user 10; commands without it change a user nobody sees.
- **Back up first** with `tools/backup.sh`, and give the person the `tools/restore.sh` command
  before the first change.
- **Gestures before the Fire launcher goes.** `com.amazon.firelauncher` draws the navigation, both
  gestures and 3-button. Disable it only after the new launcher is Home and a Gestures swipe has
  been seen working on a screenshot.
- **Never replace the accessibility list.** `enabled_accessibility_services` holds every enabled
  service, `:`-separated. Use `tools/install-gestures.sh`, which appends.
- **Remove for the user only, and only what the person ticked.** `pm uninstall --user $U`, one
  package per shell call; never without `--user`, never root.
- **Never touch:** `android`, `com.android.*`, `com.google.android.gms`, `com.amazon.kindle.otter.*`,
  `com.amazon.kindle.magpie`, the keyboard unless another is installed, Settings, SystemUI, the
  package installer. When a name says nothing, read `dumpsys package <name>` and ask.
- **Stop and say so** if the tablet's SDK is below 34: do not lower `minSdk` or bring in an APK
  built elsewhere.

The person's `backup/` and `shots/` are personal and listed in `.gitignore`: never commit them.

## Repo map

| Path | What it is |
|---|---|
| `PROMPT.md` | The prompt people paste into their agent. Safety rules live here and above. |
| `README.md`, `README.es.md` | Front page in English and Spanish: change both together. `docs/fire-tablet-setup.md` is the same job done by hand. |
| `src/app/gestos/GestureService.java` | The accessibility service: bottom strip, gestures, slide, recent apps. |
| `src/app/gestos/Gestures.java` | Pure gesture and history logic, no Android imports. |
| `src/app/gestos/SettingsActivity.java`, `Tuning.java` | Settings screen and the values it stores. |
| `test/GesturesTest.java` | Plain-Java tests, run by `build.sh` with `java -ea` before packaging. |
| `res/values/strings.xml`, `res/values-es/strings.xml` | Every text the app shows, English and Spanish. |
| `res/xml/accessibility_service.xml` | Service capabilities: screenshots yes, window content no. |
| `tools/` | `backup.sh`, `restore.sh` (`DRY_RUN=1` to preview), `install-gestures.sh`. |

## Changing the code

- Build with `./build.sh`: SDK tools only, no Gradle. A failing assert stops the build.
- Keep logic that can run without Android in `Gestures.java` and give it a test.
- No user-visible text in Java: add it to `res/values/strings.xml` and `res/values-es/strings.xml`
  in the same change.
- Keep the privacy promises in both `strings.xml` files and both READMEs true: no internet
  permission, no window content, screenshots in memory only. A change that breaks one needs the
  description updated in the same change.
- Test on a real tablet. `adb shell wm shell protolog enable-text WM_SHELL_TRANSITIONS` shows which
  animation Android actually plays (it ignores custom ones between apps). Use `am start -n` to open
  apps in tests, not `monkey`, which injects a random touch.
