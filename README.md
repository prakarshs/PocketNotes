<div align="center">

# Pocket Notes

**Your notes. Your home screen. Your way.**

A small, native Android widget for notes and checklists.<br>
Make every line your own — no account, no ads, no cloud.

[![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](docs/RELEASING.md) ![Java](https://img.shields.io/badge/Java-native-765131) ![Version](https://img.shields.io/badge/version-1.10-3C322B)

[**Get the APK**](../../releases/latest) · [Build from source](#build-from-source) · [How it works](docs/ARCHITECTURE.md)

</div>

## Make it yours

| Write | Style | Interact |
| --- | --- | --- |
| Plain text and checklists | 8 fonts and 4 font styles | Tap a checkbox to toggle |
| Multiple independent widgets | 120 colours and 12–48 sp text | Double-tap to edit, where supported |
| Resizable and scrollable | Per-item colour, size and opacity | Automatic saving and live updates |
| No mandatory title | Transparent or coloured backgrounds | Adaptive launcher icon |

Font options: Roboto, Noto Serif, Roboto Mono, Roboto Condensed, Montserrat, Fira Sans, Roboto Light and Dancing Script.

## Get started

1. Download `PocketNotes.apk` from [Releases](../../releases) and install it. Android may ask you to allow installation from that source.
2. Open Pocket Notes and tap **Add widget**, or long-press your home screen and select **Widgets → Pocket Notes**.
3. Add text or checklists. Tap **Aa** to format an item and **Background** to customize the widget surface.
4. Resize using your launcher's handles. Double-tap text to edit, or use the small pencil button if your launcher restricts gestures.

There is no Save button: edits are stored automatically. **Removing a widget permanently removes its local notes and settings.** Install updates over the existing app using the same signing certificate to keep your notes.

## Build from source

Requirements: Python 3, JDK 17 or 21, Android SDK Platform 35 and Build Tools 35.0.0.

```bash
sdkmanager 'platforms;android-35' 'build-tools;35.0.0'
python3 build_apk.py
```

On Windows, use `python build_apk.py`. The first build downloads the bundled fonts and their licences from Google Fonts; subsequent builds reuse them. The app itself is offline.

Output: `dist/PocketNotes.apk`. The build script signs and verifies the APK using a persistent local key at `~/.android/pocket-notes-debug.keystore`. Keep that key private. Android Studio is also supported with Gradle 8.9, AGP 8.7.3 and Python 3 (no Gradle wrapper is bundled).

## Under the hood

Native Java, Android `AppWidgetProvider`, `RemoteViews` and local JSON preferences. Android 12+ receives notes, formatting and the background in one widget snapshot using `RemoteCollectionItems`; Android 8–11 uses the legacy adapter. The app renders bundled typefaces before sending rows to the launcher, with native-text fallback for very large notes.

[Architecture and compatibility notes](docs/ARCHITECTURE.md) · [Release and signing guide](docs/RELEASING.md) · [Changelog](CHANGELOG.md)

## Privacy and licensing

No internet permission, tracking SDK, accounts or cloud storage. Notes are stored locally; uninstalling or removing a widget can permanently erase them. Fonts are fetched at build time under their respective SIL Open Font Licences, which are included in the APK. Fira Sans is an open alternative to Trebuchet MS.

A source-code licence has not yet been selected; font licences are separate.
