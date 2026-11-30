---
phase: 01-one-press-locked-playback-spike
reviewed: 2026-11-26T21:12:43Z
depth: standard
files_reviewed: 47
files_reviewed_list:
  - .gitignore
  - PROTOCOL.md
  - README.md
  - app/.gitignore
  - app/.metadata
  - app/README.md
  - app/analysis_options.yaml
  - app/android/.gitignore
  - app/android/app/build.gradle.kts
  - app/android/app/src/debug/AndroidManifest.xml
  - app/android/app/src/main/AndroidManifest.xml
  - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt
  - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt
  - app/android/app/src/main/res/drawable-v21/launch_background.xml
  - app/android/app/src/main/res/drawable/launch_background.xml
  - app/android/app/src/main/res/mipmap-hdpi/ic_launcher.png
  - app/android/app/src/main/res/mipmap-mdpi/ic_launcher.png
  - app/android/app/src/main/res/mipmap-xhdpi/ic_launcher.png
  - app/android/app/src/main/res/mipmap-xxhdpi/ic_launcher.png
  - app/android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png
  - app/android/app/src/main/res/raw/track_01.ogg
  - app/android/app/src/main/res/raw/track_02.ogg
  - app/android/app/src/main/res/values-night/styles.xml
  - app/android/app/src/main/res/values/styles.xml
  - app/android/app/src/profile/AndroidManifest.xml
  - app/android/build.gradle.kts
  - app/android/gradle.properties
  - app/android/gradle/wrapper/gradle-wrapper.properties
  - app/android/settings.gradle.kts
  - app/assets/AUDIO-LICENSES.md
  - app/assets/xmas-present.png
  - app/assets/xmas-present.svg
  - app/lib/main.dart
  - app/pubspec.lock
  - app/pubspec.yaml
  - app/test/readiness_status_test.dart
  - app/test/setup_permissions_test.dart
  - firmware/.gitignore
  - firmware/CMakeLists.txt
  - firmware/README.md
  - firmware/dependencies.lock
  - firmware/main/CMakeLists.txt
  - firmware/main/Kconfig.projbuild
  - firmware/main/idf_component.yml
  - firmware/main/main.c
  - firmware/sdkconfig.defaults
  - xmas-song.code-workspace
findings:
  critical: 0
  warning: 3
  info: 0
  total: 3
  necessity: 1
status: issues_found
---

# Phase 01 Code Review

## Summary

Reviewed the current Phase 01 task-commit scope, the supplied logo change, and the build READMEs. The review traced the firmware notification through Android BLE setup and native playback, checked the permission UI and widget tests, and inspected the existing release APK and audio hashes. No blocker was found in the scoped code. This was a source and existing-artifact review. The physical acceptance evidence is maintained in the phase checkpoint.

## Narrative Findings (AI reviewer)

## Warnings

### WR-01: The legacy Location prompt lacks a matching rationale

**Classification:** WARNING

**File:** `app/lib/main.dart:399`

**Issue:** The setup screen describes Bluetooth access for every Android version. The demo device runs API 28, where `app/lib/main.dart:164` opens an Android Location permission prompt. Users see the permission name in the system dialog or after denial. The Phase 01 setup plan calls for an explanation of why legacy Android requires Location permission for BLE scanning.

**Fix:** Add a short sentence to the setup rationale explaining that Android 9 through 11 require Location access to discover nearby Bluetooth devices.

### WR-02: The build instructions misidentify where the Gradle wrapper comes from

**Classification:** WARNING

**File:** `app/README.md:10`

**Issue:** The README calls the wrapper checked in. The repository tracks its properties file, and `app/android/.gitignore:1` excludes the wrapper JAR and launcher scripts. The documented Flutter build provisions those files from its SDK cache, so a clean checkout initially lacks the executable the README describes.

**Fix:** Say that Flutter supplies the wrapper scripts and JAR and the tracked wrapper properties select the Gradle version.

### WR-03: The firmware inherits unused NimBLE roles

**Classification:** WARNING

**Category:** necessity

**File:** `firmware/sdkconfig.defaults:3`

**Issue:** ESP-IDF 6.1.1 enables Central, Observer, Broadcaster, and GATT Client by default, and the local resolved configuration includes them. This firmware uses connectable advertising and a GATT server, as shown in `firmware/main/main.c:64` and `firmware/main/main.c:213`. The project stack specifies only the peripheral and server roles.

**Fix:** Explicitly disable Central, Observer, and Broadcaster in `sdkconfig.defaults`. GATT Client depends on Central and will then be disabled by Kconfig. Verify the resulting configuration retains Peripheral and GATT Server.

_Reviewed 2026-11-26T21:12:43Z at standard depth._
