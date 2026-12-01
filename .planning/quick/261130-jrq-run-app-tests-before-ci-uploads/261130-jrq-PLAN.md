---
type: quick
quick_id: 261130-jrq
title: Run app tests before CI uploads
---

1. Update `.github/workflows/build-artifacts.yml` Android job to run `flutter test --concurrency=1` and the existing native production transport JUnit suite (`:app:testDebugUnitTest`, bounded Gradle workers) before APK upload. Run Flutter tests after dependency resolution; run Gradle after the release APK build so Flutter has generated the wrapper and `local.properties`.
2. Preserve the `main` push trigger, SDK setup, versioned Android release build, 14-day artifact retention, and all PR #2 changes. Add no emulator/SIL work and no dependencies.
3. Verify the workflow with `actionlint` and run both suites (`flutter test --concurrency=1` from `app/`; `./gradlew --no-daemon --max-workers=2 :app:testDebugUnitTest` from `app/android`) where runner resources allow. The APK upload must be unreachable when either test step fails.
