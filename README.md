# Pocket Notes

**A little space for everything.**

A lightweight, native Android home-screen widget for notes and checklists. Customize every line, resize the widget, and get back to what matters. No accounts, ads, sync servers or internet permission.

![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white) ![Java](https://img.shields.io/badge/Java-native-765131) ![Version](https://img.shields.io/badge/version-1.10-3C322B)

## Features

- Resizable, scrollable widgets with independent notes and backgrounds.
- Plain text and checklists, with one-tap checkbox toggles.
- Double-tap text or available blank space to edit; pencil fallback for launcher restrictions.
- Eight font families, four styles, 12–48 sp sizes, 120 colours and per-item opacity.
- Independent background colour and opacity, including a fully transparent background.
- Automatic persistence and widget refresh; no Save button or forced heading.
- Adaptive app icon that follows your launcher's mask; themed icon support.
- Home screen with live saved-note previews and checklist counts; deleting a widget permanently deletes its local notes.

## Build

Requirements: Python 3, JDK 17 or 21, Android SDK Platform 35 and Build Tools 35.0.0.

```bash
sdkmanager 'platforms;android-35' 'build-tools;35.0.0'
python3 build_apk.py
```

On Windows use `python build_apk.py`. The first build fetches the seven bundled font families and their SIL Open Font License notices from the Google Fonts repository; later builds reuse the cached files. Internet is required for the initial font fetch, not for the app. If the download fails, retry with GitHub access. The source archive intentionally excludes generated font binaries. Android Studio builds also run the font setup task (Python 3 required); use Gradle 8.9 and AGP 8.7.3. No Gradle wrapper is bundled.

The Python script produces and verifies `dist/PocketNotes.apk`. It signs using the persistent key `~/.android/pocket-notes-debug.keystore`. Back up the key privately and never commit or publish it. Existing installations must use the same key for updates.

## Use

Open the app and tap **Add widget**, or long-press the home screen → Widgets → Pocket Notes. Resize using launcher handles. Double-tap a note to edit, tap a checkbox square once to toggle, or use the pencil fallback. Tap **Aa** for per-item formatting or **Background** for widget-wide colour and opacity. Changes save automatically.

## Architecture

- `EditorActivity`: widget dashboard, editing and per-item appearance.
- `NoteData`: local JSON preferences, per-widget lifecycle and migration.
- `NotesWidget`: app-widget provider, gesture routing and rendering.
- `NotesListService`: row rendering and legacy compatibility (Android 8–11).
- Android 12+: `RemoteCollectionItems` sends the entire state in one widget update. This preserves the v1.7 fix for deferred legacy updates observed on Android 17.
- Font families are loaded in the app from bundled resources. The app renders exact-font note text into transparent bitmaps, with native checkbox and click targets. The modern collection update remains a single snapshot. Widget width is estimated from host options; exceptional rows or snapshots over the bitmap memory budget fall back to native text (which may use a system substitute). All eight existing numeric font IDs are preserved.

## Fonts and notices

Roboto, Noto Serif, Roboto Mono, Roboto Condensed, Montserrat, Fira Sans, Roboto Light and Dancing Script. Roboto Light shares the Roboto font files; Dancing Script replaces the generic Cursive alias and may use synthetic italic. All seven font families are downloaded at build time from [Google Fonts](https://github.com/google/fonts), with their OFL notices packaged in the app's assets. Fira Sans is an open humanist alternative to Trebuchet MS; proprietary Trebuchet MS is not redistributed. The app does not fetch fonts at runtime.

## CI and releases

GitHub Actions builds and verifies a debug APK on pushes to main/master and manual runs. Download the `PocketNotes-APK` artifact. Each clean CI runner generates a different debug signing key; these builds are not upgrade-compatible with your locally signed APK. For shareable updates, publish successive APKs signed with the same private key. Never upload the key or secrets. Select a source-code licence before offering the project as open source; font licences are separate.

## Release checklist (v1.10)

1. Upgrade without uninstalling; existing widgets must retain all notes, colours and font settings.
2. Check red at 100%, 50% and 0% opacity on the home screen; verify the modern adapter is still used.
3. Try all eight font families in the same widget, including bold/italic Montserrat and Fira Sans. Check wrapping at narrow and wide widget sizes, checklist toggles and double taps after font changes. Watch `PocketNotes` logcat for `font rows` and ensure ordinary notes show `fallback=0`. Check a long list to verify safe text fallback.
4. Check the dashboard with zero, one and multiple widgets. Remove a disposable widget and verify its card disappears.
5. Check launcher icon masks and editor autosave. Test on Android 8–11 if claiming legacy compatibility.

The v1.7 background fix was confirmed by the user on Motorola Android 17. v1.10 source and patch were checked structurally; compilation, new font downloads and device rendering are not verified in the authoring environment. The app is intended for personal sideloading; Play Store publishing would require separate release signing and current policy compliance.
