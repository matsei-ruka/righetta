# Righetta

Keyboard-first minimal Android launcher for the Unihertz Titan 2 Elite.

Righetta is an independent project by Matsei Ruka. It is not affiliated with Unihertz. The home wallpapers are the owner's own artwork. The license is MIT.

Themed icons use [Lawnicons](https://github.com/LawnchairLauncher/lawnicons) by the Lawnchair team and contributors, under the Apache License 2.0. The glyph geometry and the component map are packed into `app/src/main/assets/lawnicons.rgic`. The license and notice are in `third_party/lawnicons/`. Apps that are not in that map, and apps whose system monochrome layer is missing or a solid plate, get a live tint of the official icon. Settings, About names the set.

It is written for a small, nearly square phone with a physical QWERTY keyboard, running Android 15 or newer. The home screen is a widget stack and a short list of the apps you actually open. The clock and calendar are Righetta's own widgets: movable, resizable, and removable, and other launchers can place them too. Letters from the hardware keyboard still search installed apps immediately. The soft keyboard stays hidden.

The name shown to people lives in `app/src/main/res/values/strings.xml` (`app_name`). The `applicationId` and namespace stay `dev.ruka.keyline`, so an update keeps pins, widgets, and settings.

## What this version does

- Registers as a Home launcher, and also shows an icon so you can open it before it is the default.
- Home screen, top to bottom: a large clock widget, a calendar widget with the next two events, then the apps you open most (the count is a setting, from 1 to 8). Pinned apps stay at the top of that list. The rest are ranked from launches Righetta records, and from system usage time if you grant it. The center panel never scrolls. The highlighted home app is drawn larger, in the accent color. Drag the right edge of that list, or of the full app list, to move the highlight; lift to open it. Settings can turn the haptic tick and the lift-to-open off. If the clock, calendar, and type size leave room for fewer apps than the setting, Righetta shows only what fits, and Settings says so (`6 · screen fits 6`).
- The clock and calendar ship as real app widgets (`ClockWidgetProvider`, `CalendarWidgetProvider`), so another launcher can place them. On Righetta's home they sit in the widget stack with any standard widgets you add.
- Widget edit mode: Ctrl+E. Arrows select and move. Enter resizes. Backspace removes. Ctrl+N adds, from a text list of installed widget providers. Bind permission and configure screens are the system ones.
- Text-only app rows by default. Settings has **Show icons**, which puts icons beside names on the home screen, in search, and in the app list. Long-press a name to pin or unpin it. Pinned names stay at the top and show a small dot.
- Each theme has its own home wallpaper, flower on the right, drawn behind the transparent status and navigation bars. Settings can turn the wallpaper off. The home screen has no bottom bar. Long-press an empty spot for Settings and Widgets: two lines of type over a dimmed home, closed with a tap outside or Back.
- The home screen is three panels. The clock stays in the center. Swipe right for a grid of frequent apps, swipe left for a news feed. Alt+Left and Alt+Right, or `[` and `]`, move between them. Esc returns to the clock. Typing still searches from any panel. The feed mixes UAE, world, Italian, and business sources. Each source can be turned off under Settings, Feeds. A card shows a photo when the story has one, the source name, and how long ago it was published.
- Gestures on the center panel are configurable: swipe down opens notifications, two fingers open quick settings, swipe up opens the app list, and a double tap locks the screen once the Righetta accessibility service is on. A vertical swipe there is only a gesture. Tap the time for the clock, tap the date for the calendar.
- Instant search from the physical keyboard, including while widgets are on screen. Matching is case-insensitive and ignores punctuation (`wifi` finds Wi-Fi). The app index is prepared once, so a keystroke does not rebuild it. When a typed character leaves exactly one app, that app opens and the query clears. Backspace, clearing the query, and returning to the launcher do not open it again. Settings, **Open single match automatically**, turns this off. Below the apps, search also lists up to four system settings pages, in the phone's language, such as Bluetooth or Wi-Fi. Enter, a tap, or the right-edge gesture opens that page. Settings results never open by themselves. **Show settings in search** turns the list off. A calendar row opens that event. The center panel never scrolls.
- Full app list, with pin, unpin, hide, app info, and uninstall.
- Settings for accent, type size, theme, wallpaper, home-app count, icons, usage access, update checks, and hidden apps. DataStore keeps them, including the widget order, across restarts.
- App visibility uses the launcher-intent query, not `QUERY_ALL_PACKAGES`. Calendar access is the read-only `READ_CALENDAR` permission, requested from the calendar widget. Usage access is optional and granted in system settings.
- `INTERNET` reads `update.json` from GitHub, downloads the APK named there, and can send the anonymous install ping described under Privacy. Every request is https, and cleartext is refused. A check runs about every 12 hours while the device is online, once when Righetta starts, and when you choose **Check now** in Settings. **Check for updates** turns the automatic checks off. When a newer build exists, Righetta shows a prompt (and a notification if the launcher is in the background) with the version and release notes. Update downloads the APK, checks its SHA-256, and installs it only if the package name and signing certificate match this install. The first time, Android asks you to allow Righetta to install unknown apps. After that, later updates use `USER_ACTION_NOT_REQUIRED` and skip the extra system dialog when the system allows it. Later dismisses the prompt until the next check. Skip this version ignores that version code unless the manifest marks it mandatory. **Check now** opens a full-screen log. When a newer build is available, **Install** in that log downloads and installs it. Enter does the same. Back closes the log, and the update prompt stays available.

Touch works too: tap a row to open it, hold a name to pin it, and hold an empty part of the home screen for Settings and Widgets.

## Keys

| Key | What it does |
| --- | --- |
| Letters, numbers, space | Start or extend the search. A leading space on the home screen is ignored. Letters do this even when widgets are on screen. There is no search bar. Exactly one remaining app opens immediately. Backspace does not. Settings pages are listed under the apps. |
| Up from the first app | Move onto a calendar event when one is showing. Enter opens that event. |
| Backspace | Delete a character. On an empty search, return home. In widget edit, remove the selected widget. |
| Enter | Open the highlighted app, or a settings page when that row is highlighted. If the query matches no app, Enter opens the first settings page. In widget edit, cycle that widget's size. |
| Up / Down | Move the highlight among apps, results, or widgets. |
| Left / Right | On the home screen, Right opens actions for the highlighted app. In widget edit, Left and Right move the selected widget. |
| Tab or Search | Open the app list. Tab again returns home. |
| Menu | Settings. |
| Ctrl+E | Enter or leave widget edit. |
| Ctrl+N | Add a widget. |
| Esc or Back | Leave the current screen. On the center home panel, Back stays put. On the feed or the app grid, Esc returns to the clock. With the long-press menu open, Back closes it. |
| Alt+Left / Alt+Right, or [ / ] | Move between the feed, the clock, and the app grid. Right arrow still opens app actions. |

Other Ctrl and Meta chords are left unhandled so later shortcuts can claim them. Alt still types, because the symbol layer on a phone keyboard often sends Alt plus a character.

Volume keys are left to the system.

## Privacy

After a fresh install, and again after each later version, Righetta can send one small HTTPS POST. The body is a random id created on the device, whether this report is an install or an update, the version name and version code, the previous version code when this is an update, the manufacturer, the model, the Android API level, the locale, the time zone, and the SIM and network country codes when the phone radio has them. It does not include installed apps, contacts, an Android ID, or an IMEI. The server that receives the request sees the IP address it came from. Settings, **Anonymous install ping**, turns this off. Off means nothing is sent. A build compiled without the telemetry token never sends the report. The token is supplied at build time with `RIGHETTA_TELEMETRY_TOKEN` or `telemetryToken` in `keystore.properties`, and it is not part of the source.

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

## Fonts

The theme faces are open-source fonts under the SIL Open Font License. License texts are in `third_party/fonts/`.

- Inter
- Outfit
- Space Grotesk
- Fredoka
- Playfair Display
- JetBrains Mono

## License

[MIT](LICENSE). Copyright 2026 Matsei Ruka. The bundled fonts keep their own OFL terms.
