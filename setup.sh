#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if ! command -v flutter >/dev/null; then echo 'Install Flutter and add it to PATH first.'; exit 1; fi
# Generate Android platform scaffolding in a temporary project, preserving app source.
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
flutter create --platforms=android --org com.jona --project-name jona "$tmp/jona"
if [ ! -d android ]; then cp -R "$tmp/jona/android" .; fi
mkdir -p android/app/src/main/kotlin/com/jona/jona
cp native/*.kt android/app/src/main/kotlin/com/jona/jona/
# Zstandard decoder for modern Anki packages.
if ! grep -q zstd-jni android/app/build.gradle.kts; then
  printf '\ndependencies { implementation("com.github.luben:zstd-jni:1.5.6-9@aar") }\n' >> android/app/build.gradle.kts
fi
# Keep JNI names intact: R8 can remove or rename members used by Zstandard.
# Explicitly disable shrinking in this diagnostic release.
if ! grep -q 'JONA_IMPORT_CRASH_GUARD' android/app/build.gradle.kts; then
  cat >> android/app/build.gradle.kts <<'GRADLE'
// JONA_IMPORT_CRASH_GUARD
android {
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles("jona-keep.pro")
        }
    }
}
GRADLE
fi
printf '%s\n' '-keep class com.github.luben.zstd.** { *; }' > android/app/jona-keep.pro
# Set Android launcher label.
sed -i 's/android:label="jona"/android:label="Jona"/' android/app/src/main/AndroidManifest.xml
flutter pub get
