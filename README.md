# V0.5 diagnostic crash fix
Release shrinking disabled; JNI keep rules included; native errors report the import stage. No Android runtime test was possible. A native process abort cannot be caught by Kotlin. If it persists, capture Android crash logs via wireless ADB. Existing data and application ID retained.

# Jona Android 0.4
Modern and legacy Anki APKG import; native file picker, existing Flutter WebView UI and Jona JSON backup retained.

## Build on Linux Mint
```
bash setup.sh
flutter build apk --release
```
APK: build/app/outputs/flutter-apk/app-release.apk. Install over previous Jona only if package ID and signing certificate match. Back up existing data first.

## Import
Hamburger > Import > select APKG > confirm. Standard forward/reversed two-field cards are merged as new cards; matching source or content is skipped. Supported images are embedded in local backup data. Basic HTML elements are preserved using an allowlist; custom CSS, scripts, audio, cloze, image occlusion, and Anki review history/FSRS state are not migrated. The image budget is 2 MiB uncompressed per import, and WebView localStorage has a device-specific quota; large imports may fail without committing the merge. Existing JSON restore replaces data after confirmation.

## Verification
Host reference extraction from the user's actual modern APKG: 43 cards, 2 JPEG images, 271 review logs (not imported), six deck entries including parents. Browser merge test using extracted payload and real Chromium DOM with an in-memory localStorage substitute: 43 added, 43 duplicates skipped on second import, 2 image cards, 6 decks, image element rendered, unsafe HTML removed, serialized state saved to substitute. Android compilation, native SQLite/JNI decompression and actual device storage/file dialogs remain untested. No private source deck is bundled.

Reproduce host tests with Python 3, zstd CLI, Chromium and Python Playwright installed:
```
python3 tests/check_fixture.py /path/to/anki_test.apkg /tmp/jona-payload.json
python3 tests/check_ui.py /tmp/jona-payload.json
```
The reference extraction is not the Android importer itself.

# V0.6 – Latest UI and Android integration
Uses the latest shuffle-settings HTML. Keeps the same package name, asset location and localStorage key. Includes the rating counters, deck ordering and bulk selection, CAT topics, daily box progress, review editing and whiteboard, summaries, and analytics date filters. TSV export is routed through the native save picker; Share Anki TSV saves first and then opens the Android share chooser. Full APKG export is not implemented. The V0.5 native APKG crash guard is retained, not proven to fix the device crash. Existing installations may require the same signing key to update. Do not uninstall without a verified backup.

Additional browser checks (Chromium/Playwright): `python3 tests/check_preferences.py` passed for shuffle toggle, original order, reshuffling, saved preference, Today analytics filter, and TSV bridge request. Updated fixture and UI tests passed for 43 cards, six imported deck entries, two JPEGs, zero duplicates on reimport. Browser tests use a localStorage substitute. Android compilation and phone testing are not available here. The test fixture is not included.

# V0.7 – Daily-first UI and monthly streak heatmap
Updated assets/index.html from the latest full UI, retaining native V0.6 import/export code and restoring the native TSV bridge in the new HTML. Version code 7. Same package and storage key. Host fixture and Chromium merge/preferences tests rerun successfully. Android compilation, physical-device import and sharing remain unverified. The APK is not included; build using setup.sh and Flutter. Native crash guard remains unchanged.
