# Architecture

Pocket Notes uses native Android Java APIs, without third-party runtime libraries.

```mermaid
flowchart TD
    E[EditorActivity] --> D[NoteData: local JSON preferences]
    D --> W[NotesWidget: AppWidgetProvider]
    W --> B[Background: colour and alpha]
    W --> F[FontRenderer and row rendering]
    F --> M[RemoteCollectionItems: Android 12+]
    B --> U[Full widget snapshot]
    M --> U
    U --> H[Launcher widget host]
    H -->|Checkbox / edit tap| W
    F --> L[RemoteViewsService: Android 8–11]
    L --> H
```

## Responsibilities

| Class | Role |
| --- | --- |
| `EditorActivity` | Dashboard, editing, appearance controls and autosave |
| `NoteData` | Local persistence, independent widget state, formatting migration and deletion |
| `NotesWidget` | Lifecycle, gestures, background layer, full updates and compatibility routing |
| `NotesListService` | Row rendering and the legacy collection service |
| `FontRenderer` | App-side typeface and text bitmap rendering with a bounded memory budget |
| `ColorPickerDialog` | Ordered colour grid and opacity controls |

## Why modern widget updates matter

During device testing on Android 17 with Motorola Launcher3, the legacy collection refresh updated text and checkboxes but left the widget background unchanged. ADB showed the intended ARGB values and locally rendered pixels were correct, while Android logged deferred widget updates. Switching to `RemoteCollectionItems` on Android 12+ and sending the entire state through `updateAppWidget()` resolved the observed behaviour. Older Android releases retain the legacy service path.

## Font rendering

The editor loads bundled font resources directly. For the widget, the app renders text to transparent bitmaps using the selected typeface, size, style and colour. This avoids relying on a launcher's interpretation of font aliases. Checkbox controls and row click targets remain native. Very large rows or snapshots exceeding the bitmap budget fall back to native text, which may use a substitute typeface. The bitmap width is estimated from the widget host's size options.

The eight choices are backed by seven open font families; Roboto Light shares Roboto resources. `fetch_fonts.py` obtains the fonts and their SIL Open Font Licence notices from Google Fonts during the build. No runtime network access is required.

## Compatibility

- Minimum SDK: 26 (Android 8); compile SDK: 35; target SDK: 34.
- Actual v1.10 widget and editor screenshots were supplied from a Motorola Edge 70 Fusion running Android 17. Other devices and the Android 8–11 path have not been independently verified for this release.
- Double-tap editing detects two delivered widget clicks within 450 ms; some launchers may restrict activity starts. The pencil remains available.
- Widget deletion intentionally removes the associated notes. There is no cloud sync or backup/restore feature.
