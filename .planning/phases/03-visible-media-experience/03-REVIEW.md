---
phase: 03-visible-media-experience
reviewed: 2026-12-01T20:20:40Z
depth: standard
files_reviewed: 6
files_reviewed_list:
  - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt
  - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt
  - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt
  - app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt
  - app/lib/main.dart
  - app/test/readiness_status_test.dart
findings:
  critical: 0
  warning: 0
  info: 0
  total: 0
  necessity: 0
status: clean
---

# Phase 03 Code Review

## Summary

Reviewed app changes from `0ff06af` through `df63ef8` and rechecked the original findings against `37a1ddf`. The fix closes all five blockers and three warnings from the initial review. The remaining readiness notification warning was closed in `b7d20c4`; the executor verified the fix with the constrained Kotlin unit-test task. This was a source-only recheck. Android device acceptance remains pending.

## Narrative Findings (AI reviewer)

## Follow-up resolved

### WR-04: Legacy readiness notification can keep displaying setup text after connection

**Severity:** WARNING
**File:** `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt:169-170`, `:257-263`, `:420-433`, `:533-538`
**Issue:** Foreground promotion posts “Setting up button.” Successful CCCD confirmation updates the Flutter snapshot only. If audio preparation completed before foreground promotion, there is no player change after `Ready` to refresh the notification. On a device that shows the readiness notification, such as the API 28 target, it can retain the setup text until a later audio transition. The `Ready` detail also claims the offline playlist is ready even when the player is preparing or has a retryable error.
**Resolution:** `b7d20c4` publishes connection-only detail on CCCD confirmation and refreshes the readiness notification when no media notification is active. Kotlin tests passed.

## Closed Findings

| Original finding | Closure verified in `37a1ddf` |
| --- | --- |
| CR-01, inactive Android media visibility | Playback uses foreground notification ID `43`, readiness uses `42`, and hide releases the media session, returns the foreground type to `connectedDevice`, and cancels `43`. The platform cancels the previous foreground notification when its ID changes, including when the readiness post itself is suppressed. [Android 13 foreground notification switching](https://github.com/aosp-mirror/platform_frameworks_base/blob/android-13.0.0_r1/services/core/java/com/android/server/am/ActiveServices.java#L1964-L1971) |
| CR-02, successful BLE subscription remained at `Subscribing` | The successful CCCD callback publishes `Ready` directly and leaves the transport and its selected track intact. See `ReadinessService.kt:257`. |
| CR-03, focus loss could leave pending playback | Each request has its own identity and listener. A current loss pauses the transport, including when awaiting preparation, and abandons the request. Abandon retires the identity before contacting Android, so a queued callback for an old request cannot pause newer playback. See `ReadinessService.kt:328`. |
| CR-04, stale notification and session actions | Legacy intents carry a unique publication identity in their extras and identity URI. The router requires a matching non-null identity and stops stale-only service starts. Modern callbacks check the session object and publication identity. Hiding retires both. See `ReadinessService.kt:115`, `:420`, `:436`, and `:604`. |
| CR-05, setup recovery discarded the catalog | Local recovery updates the status and detail while retaining existing media data. Later snapshots can refresh the catalog without replacing the recovery text. See `app/lib/main.dart:69`, `:276`, and `:364`. |
| WR-01, retry reused a failed player | Start and pause exceptions retire the player into a retryable phase. Position reads are best effort, and immediate preparation failure returns `false`. See `PlaylistTransport.kt:81`, `:221`, and `:239`. |
| WR-02, tests bypassed production command and media projections | The GATT path and focused JVM tests share `ButtonCommandRouter` with a focus-aware Play seam. Production `PlaybackState` consumes the action and playback projections tested by the JVM suite. See `PlaylistTransport.kt:302` and `ReadinessService.kt:390`. |
| WR-03, BLE disconnect showed restart instructions | Transport loss alone no longer sets the Play recovery flag. The app sets it when a Play request cannot reach an available transport. See `app/lib/main.dart:82` and `:108`. |
