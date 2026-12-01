---
phase: 03-visible-media-experience
plan: 02
subsystem: android-media-ui
tags: [kotlin, flutter, widget-tests, media-transport]

# Dependency graph
requires:
  - phase: 03-visible-media-experience
    provides: Native playlist transport, app controls, and Android media session from Plan 03-01
provides:
  - Deterministic native retry, pause-position, action-routing, and stale-callback coverage
  - Flutter coverage for empty, one-song, duplicate-title, loading, error, retry, and constrained-layout states
  - Readiness visibility while playlist content scrolls and distinct BLE recovery guidance
  - Clear stale player errors when a new track preparation supersedes the failed attempt
affects: [03-visible-media-experience, visible-media-experience]

# Actuals (#2632)
actuals:
  tokens: 8903
  tasks: 2
  commits: 3
commits: 3
plan_head_before: 770d137cb705096bc9faed44711c7b72b4ed391a
plan_head_after: f9689ee2dd895ef4f45fceefde538fd32ad80b0f

# Tech tracking
tech-stack:
  added: []
  patterns:
    - Project track errors from native transport phase and clear them when a replacement preparation begins
    - Keep readiness outside the playlist scroll viewport so it remains visible on short screens

key-files:
  created: []
  modified:
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt
    - app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt
    - app/lib/main.dart
    - app/test/readiness_status_test.dart

key-decisions:
  - Keep the native transport as the source of selected track, preparation, playback, and error state.
  - Clear a previous track error as soon as a new preparation attempt begins.
  - Pin the readiness card above the vertically scrolling app content.

requirements-completed: [UI-01, BG-02]

coverage:
  - id: D1
    description: Native transport retry, pause position, reset, action routing, and stale callbacks are covered by fake-player tests.
    requirement: UI-01
    verification:
      - kind: unit
        ref: app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt
        status: pass
    human_judgment: false
  - id: D2
    description: Flutter reflects native empty, loading, retryable failure, rejected retry, BLE failure, selection, and short-screen states.
    requirement: UI-01
    verification:
      - kind: automated_ui
        ref: app/test/readiness_status_test.dart
        status: pass
    human_judgment: false
  - id: D3
    description: Native MediaSession and notification projections retain Play/Pause and Next while inactive media controls remain hidden.
    requirement: BG-02
    verification:
      - kind: unit
        ref: app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt#mediaProjectionPublishesPlayPauseAndNextButNeverStop
        status: pass
    human_judgment: true
    rationale: Physical notification and lock-screen appearance and synchronization on API 28 and API 33+ still require the phase device acceptance run.

# Metrics
duration: 12min
completed: 2026-12-01
status: complete
---

# Phase 03 Plan 02: Media State Edges and Accessibility Summary

**Native retry and callback races are covered, and the app keeps readiness and recovery actions visible across empty, loading, failure, duplicate-title, and short-screen states.**

## Performance

- **Duration:** 12 minutes
- **Started:** 2026-12-01T19:51:57Z
- **Completed:** 2026-12-01T20:03:45Z
- **Tasks:** 2
- **Files modified:** 5 implementation/test files

## Accomplishments

- Added fake-player coverage for selected-track retry after preparation failure, fresh-player playback from the beginning, stale prepare/failure/completion callbacks, pause-position retention, physical short-press resume, system action routing, and Stop/final reset.
- Cleared a prior player error when the native transport begins preparing a replacement track, while preserving the active error until that point.
- Kept the readiness card visible above the playlist scroll area and displayed the native BLE failure detail with its separate Retry setup instruction.
- Added Flutter widget coverage for zero and one song, duplicate labels selected by stable index, preparation and retry state, rejected retry fallback, BLE failure, long text, and short-screen scrolling.

## Task Commits

1. **Task 1: Cover selection retries, errors, ordering, and callback races natively** - `e18713b` (`test`)
2. **Task 1: Clear superseded native player errors** - `3614729` (`fix`)
3. **Task 2: Cover resolved visible media states** - `f9689ee` (`feat`)

## Files Created/Modified

- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt` - Added the player-error phase projection used to supersede old errors on a new preparation.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` - Clears stale player error state when a new preparation begins.
- `app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt` - Covers retry identity, callback races, pause position, action routing, and error projection.
- `app/lib/main.dart` - Pins readiness above the scrolling content and adds a distinct BLE retry instruction.
- `app/test/readiness_status_test.dart` - Covers resolved UI states and index-based row selection.

## Decisions Made

- Reused the existing native transport and platform channel as the authoritative state source.
- Kept physical notification and lock-screen validation for the later device acceptance checkpoint.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Clear stale player errors when replacement preparation begins**
- **Found during:** Task 1
- **Issue:** Selecting another track after a preparation failure left the old player error in `ReadinessService`, so the app could show an error for a track that was no longer selected.
- **Fix:** Project player error state from the transport phase and clear it on `PREPARING`; retained errors remain visible while the failed track is still current.
- **Files modified:** `PlaylistTransport.kt`, `ReadinessService.kt`, `PlaylistTransportTest.kt`
- **Verification:** `:app:testDebugUnitTest` passed with 25 tests.
- **Committed in:** `3614729`

The base implementation already contained most transport retry and generation guards from Plan 03-01, so this plan added deterministic coverage around those behaviors rather than reimplementing them.

## Verification

- `cd app/android && ./gradlew --no-daemon --max-workers=1 -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest` - passed, 25 tests.
- `cd app && /home/robert/flutter/bin/flutter test --concurrency=1` - passed, 20 tests.
- `/home/robert/flutter/bin/dart format app/lib/main.dart app/test/readiness_status_test.dart` - passed.
- `git diff --check` - passed.

## Issues Encountered

- An initial widget run used `pumpAndSettle` while the preparation button spinner was active. The test now pumps the expected frames without waiting for an indeterminate animation to settle.
- The initial widget assertions exposed missing BLE recovery copy; the UI now displays the native detail and the setup retry instruction separately.

## Known Stubs

None found in the files changed by this plan.

## Threat Flags

None. The plan adds no exported component, permission, network endpoint, or new trust-boundary input.

## Next Phase Readiness

Automated native and Flutter coverage is ready for the phase's device acceptance. Validate notification and lock-screen appearance and synchronization on the API 28 phone and an API 33+ device.

## Self-Check: PASSED

- Summary file exists at `.planning/phases/03-visible-media-experience/03-02-SUMMARY.md`.
- Task commits `e18713b`, `3614729`, and `f9689ee` are present in the current branch history.

---
*Phase: 03-visible-media-experience*
*Completed: 2026-12-01*
