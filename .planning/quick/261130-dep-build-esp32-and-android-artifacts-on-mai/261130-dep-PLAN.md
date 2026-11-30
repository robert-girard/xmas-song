---
quick_id: 261130-dep
type: execute
autonomous: true
requirements:
  - CI-01
files_modified:
  - .github/workflows/build-artifacts.yml
estimate:
  tokens: 10000
  raw_tokens: 10000
  tasks: 1
  confidence: low
must_haves:
  truths:
    - A push to main, including a merge, starts independent ESP32 firmware and Android release APK builds.
    - A successful run exposes xmas_button.bin and an arm64 release APK as separate artifacts retained for 14 days.
    - Each build fails if its expected output is missing, and workflow jobs only receive contents: read.
  artifacts:
    - path: .github/workflows/build-artifacts.yml
      provides: Push-to-main CI builds and uploads both deliverables
      contains: actions/upload-artifact
  key_links:
    - from: .github/workflows/build-artifacts.yml
      to: firmware/build/xmas_button.bin
      via: ESP-IDF job builds firmware/xmas_button and uploads the nonempty binary
      pattern: firmware/build/xmas_button.bin
    - from: .github/workflows/build-artifacts.yml
      to: app/build/app/outputs/flutter-apk/app-release.apk
      via: Flutter job builds the Android arm64 release APK and uploads the nonempty APK
      pattern: android-arm64
---

<objective>
Add a GitHub Actions workflow that builds and stores the firmware binary and Android arm64 release APK whenever code is pushed to main.

Purpose: Make the two demo deliverables repeatable and downloadable from GitHub Actions without introducing release publishing or secrets.
Output: `.github/workflows/build-artifacts.yml` with independent, read-only build jobs and 14-day artifact retention.
</objective>

<execution_context>
@/home/robert/.codex/gsd-core/workflows/execute-plan.md
</execution_context>

<context>
@AGENTS.md
@firmware/CMakeLists.txt
@firmware/sdkconfig.defaults
@app/android/app/build.gradle.kts
@app/pubspec.yaml

Use ESP-IDF 6.1.1 in the official `espressif/idf:v6.1.1` container, pinned to manifest digest `sha256:2b4f966c37eaedc19542b0637a5f850b2eff9478d8e858192aa0073d92c2dc91`. Run `idf.py set-target esp32` before `idf.py build`; the output is `firmware/build/xmas_button.bin`.

Install the official Flutter 3.50.1 stable Linux archive and verify SHA-256 `4ad17fc8462fbcef2ba19ff4a78c0a16b7147fde1add8578e267ea62cdb92678` before extracting it. Flutter includes the matching Dart SDK. Use JDK 17, Android SDK platform 36, and the NDK version declared by `app/android/app/build.gradle.kts` through `flutter.ndkVersion`. Build with `flutter build apk --release --target-platform android-arm64`; the expected file is `app/build/app/outputs/flutter-apk/app-release.apk`.

The user requested GitHub Actions only, with a `push` trigger restricted to `main` (which includes merge commits), two independent jobs, `contents: read`, no secrets, separate artifacts, and `retention-days: 14`. The existing CI-01 requirement was deferred in the roadmap; this request activates the build-artifact portion of that requirement without adding path filters or unrelated CI behavior.
</context>

## Source audit

| Source | Item | Plan coverage | Status |
|--------|------|---------------|--------|
| GOAL | Build and retain ESP32 firmware and Android arm64 APK artifacts on pushes to `main` | Task 1 | COVERED |
| REQ | CI-01: build checks for firmware and Android app | Task 1 | COVERED; the current explicit request sets the trigger to every push to `main`, without path filters |
| RESEARCH | ESP-IDF 6.1.1, Flutter 3.50.1, JDK 17, SDK 36, declared NDK, checked container digest and archive hash | Task 1 | COVERED |
| CONTEXT | No separate quick-task CONTEXT.md supplied; current user request and AGENTS.md constraints are captured above | Task 1 | COVERED |

<tasks>

<task type="auto">
  <name>Task 1: Build and upload the firmware and arm64 APK on main pushes</name>
  <files>.github/workflows/build-artifacts.yml</files>
  <action>Create `.github/workflows/build-artifacts.yml` with `on.push.branches: [main]` and two independent jobs, each declaring only `contents: read`. The firmware job uses the official ESP-IDF 6.1.1 container pinned to the verified manifest digest, checks out the repository, runs `idf.py set-target esp32` and `idf.py build` from `firmware/`, asserts `test -s firmware/build/xmas_button.bin` from the repository root, and uploads that file with a firmware-specific artifact name and `retention-days: 14`. The Android job installs JDK 17, Android SDK platform 36, the NDK version resolved by Flutter from the app Gradle declaration, and the official Flutter 3.50.1 stable archive after validating its specified SHA-256; use Flutter's bundled Dart and `app/pubspec.lock` via `flutter pub get`. Set `working-directory: app` for Flutter commands, run `flutter build apk --release --target-platform android-arm64`, assert `test -s build/app/outputs/flutter-apk/app-release.apk`, and upload that file under a separate Android-specific artifact name with `retention-days: 14`. Keep both jobs independently runnable; do not add secrets, path filters, publishing, or deployment. This workflow delivers the user's explicit CI request and the build-artifact portion of CI-01.</action>
  <verify>
    <automated>/tmp/xmas-actionlint.hhWZt4/actionlint .github/workflows/build-artifacts.yml</automated>
  </verify>
  <done>The workflow triggers on pushes to main, runs the ESP-IDF and Android arm64 release builds as separate jobs, fails each job when its named output is absent or empty, and uploads both artifacts independently with 14-day retention and read-only repository permissions.</done>
</task>

</tasks>

<threat_model>
## Trust Boundaries

| Boundary | Description |
|----------|-------------|
| GitHub runner to repository | Workflow code checks out repository contents and invokes build tools; jobs must not receive write-capable repository permissions or secrets. |
| GitHub runner to toolchain sources | Firmware container and Flutter SDK are downloaded toolchain inputs that execute during CI. |

## STRIDE Threat Register

| Threat ID | Category | Component | Severity | Disposition | Mitigation Plan |
|-----------|----------|-----------|----------|-------------|-----------------|
| T-261130-01 | Elevation of Privilege | GitHub Actions jobs | medium | mitigate | Set job permissions to `contents: read` and omit secrets, publishing, and deployment credentials. |
| T-261130-02 | Tampering | Downloaded build toolchains | medium | mitigate | Pin the ESP-IDF container to the verified manifest digest and verify the official Flutter archive against its verified SHA-256 before extraction. |
| T-261130-SC | Tampering | Build toolchain acquisition | high | mitigate | Use the official Espressif image and Flutter stable archive with the provided immutable digest and checksum; do not install additional third-party packages. |
</threat_model>

<verification>
Run `/tmp/xmas-actionlint.hhWZt4/actionlint .github/workflows/build-artifacts.yml`. The workflow itself must check each artifact path with `test -s` before upload, so a successful job run proves the corresponding build emitted a nonempty deliverable.
</verification>

<success_criteria>
A push to `main` starts both independent jobs. A successful run provides separate downloadable `xmas_button.bin` and Android arm64 release APK artifacts, each retained for 14 days. Both jobs use only `contents: read`, and neither needs secrets.
</success_criteria>

<output>
Create `.planning/quick/261130-dep-build-esp32-and-android-artifacts-on-mai/261130-dep-SUMMARY.md` when done.
</output>
