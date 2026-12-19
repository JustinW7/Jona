# Jona Android v0.17 — Box copy and file transfer

Includes the v0.16 review completion, compact editor, collapsed deck preference and updated Recall Results. The question-copy icon is beside the card position. Daily Practice boxes have separate open and copy controls; a box copy includes only its questions and answers and leaves the current position unchanged. Native clipboard is used on Android.

## Build on Linux
```bash
bash setup.sh
flutter build apk --release --split-per-abi
```
For a universal APK, use `flutter build apk --release` instead. The package/application ID remains `com.jona.jona`; keep the same signing key to install over a previous release. The interactive HTML is also available in `docs/index.html`, identical to `assets/index.html`.

## Import and export
Open Settings → Data management (or use the drawer). Select JSON to restore (replacement with confirmation), Anki text to merge TSV/TXT/CSV (preview and duplicate skipping), or Anki APKG to merge compatible basic cards via Android's document picker. The Dart bridge now actually routes text files to the HTML importer. JSON and Anki text exports can be saved or saved and shared via the Android document picker. The standalone HTML supports JSON and text import; APKG import needs Android. TSV is text only and does not preserve scheduling or attachments. APKG support remains limited to compatible basic/reversed card templates and supported embedded images, with a 2 MB total image budget; unsupported media is reported and omitted. The WebView localStorage quota and APKG import size/card limits still apply. Full APKG export is not available. Export a full JSON backup before installing the update.

## Validation
`node tests/check_v17_logic.cjs` exercises quoted text parsing, native bridge message payloads, current-question copy, exact box-copy scope, final-arrow completion, skipped counts, JSON validation and text merge duplicate detection using a mock DOM (not an Android device). JavaScript syntax, setup shell syntax, identical HTML copies and archive integrity checked. Flutter SDK and usable Chromium are not present in the build environment; Android/Kotlin compilation, visual browser testing, native pickers, actual clipboard and physical-device import/export are unverified.

Earlier release notes below are historical.

# Jona Android v0.15 — Recall Results

Includes compact four Resume slots, review deck hierarchy, and shared completion report with Copy Results. Native Flutter clipboard bridge added; standalone HTML retains browser clipboard fallback. Progress is change in Good + Easy share in percentage points; unavailable for missing baseline. Review time is summed across rated cards. Build with bash setup.sh and flutter build apk --release. Android build and device testing not performed.

# Jona Android v0.14 — Four Resume slots

Integrates the four-slot Resume HTML, with a maximum of four recent decks, saved session positions, and split deck-row touch areas. Native Dart/Kotlin and launcher artwork retained from v0.13. The resume state is stored separately in WebView localStorage. Build using `bash setup.sh` then `flutter build apk --release`. Standalone UI: `docs/index.html`.

Validation: JavaScript and setup script syntax, matching HTML copies, ZIP integrity. Android compilation and device-level resume testing not performed. Previous release tests below are historical.

# Jona Android v0.13 — Branding update

Adds the selected circular-arrow Jona flashcard logo as Android launcher artwork (legacy density assets and adaptive icon), browser favicon and compact in-app heading/drawer icon. The existing UI text, application logic, Dart/Kotlin source and storage schema are unchanged. `bash setup.sh` installs the icon resources before building.

Validation for this release: JavaScript equality and syntax, shell syntax, resource XML parsing, ZIP integrity. Android build and visual device testing not performed. Prior performance results below are from v0.12, not new measurements.

# Jona Android v0.12 — Performance edition

Based on v0.11. Existing compact black UI, Daily Practice boxes, cross-box navigation, media editor, learning modes, and backup schema are retained. Native Dart/Kotlin code is unchanged. Derived in-memory indexes speed up deck/card lookup, home counters, and box membership; cached statistics invalidate on saves, data replacement, due-time boundaries, and day changes. All existing synchronous data writes remain in place. TSV export restores the native Android bridge (including share flag).

Build: `bash setup.sh` then `flutter build apk --release`. Standalone UI: `docs/index.html`.

## Validation
Chromium tests: cross-box navigation, feedback completion, shuffle preferences, native TSV bridge message, host-side Anki fixture extraction and browser import (43 cards, 2 images, 6 deck entries, zero duplicate cards on repeat). Synthetic benchmark: 20,000 text cards, 201 decks, 5 runs each, median initial JavaScript + home render 82.4 ms (v0.11) vs 49.3 ms (v0.12); cached home rerender 59.6 ms vs 5.4 ms. These timings exclude Android/Flutter/WebView startup, and use an in-memory storage substitute. `tests/check_performance.py` accepts the previous standalone HTML as an optional baseline. Browser performance marks: `jona-home-js`, `jona-home-paint-proxy`.

## Limitations
Not an APK build or physical-device test. Full JSON still loads at startup and is saved synchronously. SQLite migration, true disk-level lazy loading, external media storage, native startup profiling, and full FSRS/APKG export remain pending. Android native save/share and importer execution remain unverified. Camera thumbnail capture, installed sound recorder dependency and WebView storage limits are unchanged. Back up existing data before updating.
