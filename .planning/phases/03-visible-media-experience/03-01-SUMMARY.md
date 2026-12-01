---
phase: 03-visible-media-experience
plan: 01
subsystem: android-media-ui
tags: [kotlin, flutter, mediasession, mediastyle, audio-focus]

# Dependency graph
requires:
  - phase: 02-complete-three-command-control
    provides: Serialized native playlist transport, BLE commands, and pause/stop behavior
provides:
  - Native pre-setup bundled catalog and composite readiness/player snapshots
  - Flutter selection and Play/Pause/Stop controls backed by the native transport
  - Android MediaSession and MediaStyle notification with Play/Pause and Next
affects: [03-02, 03-03, visible-media-experience]

# Actuals (#2632)
actuals:
  tokens: 13876
  tasks: 1
  commits: 1
commits: 1
plan_head_before: 0ff06af4dbcaa21730cc9e845bf073871704c45e
plan_head_after: 45dfa67e466b125294b85a79474183f4e137b44b

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Native MediaSession and framework MediaStyle project confirmed transport snapshots to system controls
    - Main-looper serialization for Flutter, BLE, MediaSession, player, and audio-focus transitions

key-files:
  created: []
  modified:
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt
    - app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt
    - app/lib/main.dart
    - app/test/readiness_status_test.dart

key-decisions:
  - Keep the native transport as the single state authority for app, button, and system media actions.
  - Make the ordered catalog available before BLE setup while gating commands on native transport availability.
  - Hide inactive media controls while retaining the connected-device foreground service and GATT readiness.
  - Preserve the MediaPlayer on Pause so a later short press resumes at its saved position.

requirements-completed: [UI-01, BG-02]
coverage:
  - id: D1
    description: Flutter renders the native song catalog and sends selection and transport commands without optimistic state.
    requirement: UI-01
    verification:
      - kind: unit
        ref: app/test/readiness_status_test.dart#renders native catalog before setup and dispatches confirmed media commands
        status: pass
    human_judgment: false
  - id: D2
    description: Native playback state projects Play/Pause and Next to Android MediaSession and MediaStyle surfaces.
    requirement: BG-02
    verification:
      - kind: unit
        ref: app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt#mediaProjectionPublishesPlayPauseAndNextButNeverStop
        status: pass
    human_judgment: true
    rationale: Physical notification and lock-screen rendering and synchronization on API 28 and API 33+ devices were not checked in this task.

# Metrics
duration: 23min
completed: 2026-12-01
status: complete
---

# Phase 03 Plan 01: Native Media Tracer Summary

**Native playlist selection now drives confirmed Flutter state, Android MediaSession metadata, and the active media notification while BLE readiness remains active when playback is hidden.**

## Performance

- **Duration:** 23 minutes
- **Started:** 2026-12-01T19:26:18Z
- **Completed:** 2026-12-01T19:48:56Z
- **Tasks:** 1
- **Files modified:** 6 implementation/test files

## Accomplishments

- Exposed the ordered Jingle Bells / Deck the Halls catalog before setup and added validated selection, Play, Pause, and Stop channel commands.
- Extended `PlaylistTransport` with confirmed-playing state, pause-position retention, same-song restart, selection during playback, stale callback protection, and disposed-Play rejection.
- Added framework `MediaSession` metadata/state and `Notification.MediaStyle` Play/Pause and Next actions. API 28 uses explicit immutable service actions; API 29+ adds and removes the media playback foreground type with playback activity.
- Kept readiness status independent of track preparation and media notification visibility; routed button, Flutter, system media, and audio-focus transitions on the service main looper.
- Added native transport/routing/focus projection tests and Flutter widget coverage for pre-setup catalog rendering, selected semantics, and channel commands.

## Task Commits

1. **Task 1: Trace app song selection through native confirmation to Android media surfaces** - `45dfa67` (`feat`)

## Files Modified

- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt` - Selectable catalog transport, confirmed state, position, and deterministic system-action/focus policy seams.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` - Composite snapshots, MediaSession, MediaStyle notification, audio focus, and foreground-type projection.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt` - Validated media channel command dispatch.
- `app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt` - Native transition, stale action, focus, and media-action projection coverage.
- `app/lib/main.dart` - Native catalog, selected song list, and app transport controls.
- `app/test/readiness_status_test.dart` - Catalog and channel interaction widget coverage.

## Decisions Made

- Kept the existing Kotlin `PlaylistTransport` and `ReadinessService` as the sole playback authority.
- Returned catalog data from the native snapshot even before a readiness service instance exists.
- Used platform Android media APIs only; no runtime dependencies, manifest permissions, exported components, or protocol changes were introduced.
- Treated audio-focus loss as a serialized pause and abandoned focus when playback becomes inactive.

## Verification

- `cd app && /home/robert/flutter/bin/flutter test --concurrency=1` - passed, 14 tests.
- `cd app/android && ./gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest` - passed.
- `cd app && GRADLE_OPTS='-Dorg.gradle.workers.max=1 -Dorg.gradle.daemon=false' /home/robert/flutter/bin/flutter build apk --debug --target-platform android-arm64` - passed; produced `app/build/app/outputs/flutter-apk/app-debug.apk`.
- `git diff --check` - passed.

## Deviations from Plan

None. The physical API 28 and API 33+ notification/lock-screen acceptance remains in the later device verification plan.

## Issues Encountered

- The first Kotlin run reported a Kotlin daemon incremental-cache collision and initially found duplicate test declarations from patch application. Removed the duplicate declarations and reran the suite with in-process Kotlin compilation; the final suite passed.

## Known Stubs

None found in the six implementation/test files changed by this plan.

## Threat Flags

None. Media actions target the existing non-exported service; no new exported component, permission, network endpoint, or trust-boundary schema was added.

## Next Phase Readiness

The native and Flutter tracer is ready for Plan 03-02 expansion. Validate system notification and lock-screen behavior on the API 28 acceptance phone and an API 33+ device in the phase’s device checkpoint.

## Self-Check: PASSED

- Summary exists at `.planning/phases/03-visible-media-experience/03-01-SUMMARY.md`.
- Task commit `45dfa67` is present at `plan_head_after`.
- Plan commit ledger records one task commit from `plan_head_before` to `plan_head_after`.
