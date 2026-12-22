# Development

Build, signing, and release notes moved from the README.

## Requirements

- JDK 17 or newer (the project compiles to JVM 17).
- Android SDK platform 37 (Android 17) and build-tools. Command-line tools or Android Studio both work.
- A device or emulator on Android 15 (API 35) or newer. The Titan 2 Elite qualifies. Older phones will reject the install.

Set `ANDROID_HOME` to the SDK directory. Gradle also reads `local.properties` (`sdk.dir=...`) if you prefer that. That file is gitignored.

## Build

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew assembleDebug testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It is large because it includes Compose debug metadata.

For a phone install, build the shrunk release. It is minified with R8 and signed with the Righetta release key. Every update has to use that same key. A debug build uses the Android debug keystore (`androiddebugkey` / `android`) and cannot be updated by a release build, or the other way around.

Create `keystore.properties` next to `settings.gradle.kts` (it is gitignored). `keystore.properties.example` shows the keys. Point `storeFile` at the keystore, which is also gitignored:

```text
storeFile=release.jks
storePassword=…
keyAlias=keyline
keyPassword=…
```

Environment variables override the file: `KEYLINE_STORE_FILE`, `KEYLINE_STORE_PASSWORD`, `KEYLINE_KEY_ALIAS`, `KEYLINE_KEY_PASSWORD`.

```bash
./gradlew :app:releaseApk :app:writeUpdateManifest
```

The installable file is:

```text
app/build/outputs/apk/release-named/righetta-0.6.1.apk
```

`assembleRelease` writes the same bits to `app/build/outputs/apk/release/app-release.apk`. `writeUpdateManifest` rewrites `update.json` with that APK's version, SHA-256, and the GitHub release URL. The manifest URL itself is `BuildConfig.UPDATE_MANIFEST_URL`, which defaults to `https://raw.githubusercontent.com/matsei-ruka/righetta/main/update.json`.

Unit tests cover search ranking, hardware keys, screen navigation, widget order, and which apps land on the home screen. They run on the JVM:

```bash
./gradlew testDebugUnitTest
```

## Install on the phone

Enable USB debugging, connect the Titan 2 Elite, and accept the debugging prompt.

```bash
adb devices
adb install -r app/build/outputs/apk/release-named/righetta-0.6.1.apk
```

Release APKs are signed with the release key and `signing/righetta.lineage` using APK Signature Scheme v3. The previous certificate is the debug certificate used for 0.4.x, and it is granted installed-data, so 0.5.1 and later replace 0.4.1 and keep pins, widgets, and settings. v2 is not included: this app's minSdk is 35, and apksigner does not emit a v2 signature for that range. `0.5.0` was signed with the release key alone, without this lineage, so it still conflicts with 0.4.1. `0.5.1` could replace 0.4.1 but crashed on launch because shrinking removed a WorkManager constructor. `0.5.2` fixes that. After either is installed, later release builds replace it and keep its data.

Open Righetta once from your current launcher so you can confirm it runs:

```bash
adb shell am start -n dev.ruka.keyline/.MainActivity
```

## Make it the home screen

Press the Home key. Android asks which home app to use. Choose **Righetta** and confirm **Always**.

You can also open the system screen directly:

```bash
adb shell am start -a android.settings.HOME_SETTINGS
```

On current Android releases this role command selects it without the dialog:

```bash
adb shell cmd role add-role-holder android.app.role.HOME dev.ruka.keyline
```

If that command is rejected, use Home settings instead.

To go back to the previous launcher, open Home settings again (from Righetta: Menu, or the Settings text button) and pick the other app. Uninstalling Righetta also returns you to the system chooser.

## Rename

The visible name is `app_name` in `app/src/main/res/values/strings.xml`. Leave `applicationId` and `namespace` as `dev.ruka.keyline` so an update replaces the installed app and keeps its data. Changing `applicationId` is a new install. Pins and hidden apps stay with the old id.

## Layout of the code

```text
domain/model          apps, preferences, and the actions a result can run
domain/search         FuzzyRanker — pure matching, no Android types
domain/widget         widget stack order, span, and encoding
domain/home           frequent-app ranking and calendar time labels
domain/input          KeyInterpreter — hardware keys to commands
domain/nav            NavReducer — commands to screen changes and effects
domain/update         manifest parsing, version check, checksum, certificate match
data/apps             package manager reads, launch, app info, uninstall
update                the https fetch, WorkManager check, and PackageInstaller session
data/calendar         read-only CalendarContract query
data/prefs            DataStore for theme, pins, launch history, and widget layout
widget                AppWidgetProviders, host, and bind/configure flow
ui                    Compose screens and LauncherViewModel
```

Search is a list of `SearchItem`s. Contacts or actions can be added by putting more items in that list and mapping the chosen id to a `LauncherAction`. The only action today is starting an activity.

Keyboard behavior is `KeyInterpreter` plus `NavReducer`. A per-key shortcut can become a new command in front of the reducer. Ctrl and Meta are already passed through unhandled.

The home screen is a column: clock, then pins. A widget host can be inserted between them later.

Preferences survive in DataStore (`keyline`), including across backup.

