---
phase: 02-complete-three-command-control
plan: 02
subsystem: physical-acceptance
tags: [esp-idf, android, ble, locked-screen, offline-playback]

# Dependency graph
requires:
  - phase: 02-complete-three-command-control
    provides: Three-command firmware, Android transport, and production playlist tests
provides:
  - Identified ESP32 image and inspected arm64 release APK used in the physical run
  - User-verified locked/offline short, double, and long gesture and ordered playlist behavior
  - Physical evidence record with artifact identity, install continuity, outcomes, and measurement limits
affects: [Phase 3 media experience, Phase 4 recovery and repeatable demo]

# Actuals (#2632), tokens are chars/4 for the realized physical evidence artifact.
actuals:
  tokens: 1876
  tasks: 2
  commits: 11
  plan_head_before: 87562a41c12cc11e37076f183e06a06d9fec462a
  plan_head_after: a9fa8388232a955e94262319d517a2faa8de8fbe

# Tech tracking
tech-stack:
  added: []
  patterns: [Sequential bounded release builds, exact-artifact hash and signer verification, in-place app update with package-data continuity]

key-files:
  created:
    - docs/phase-02-physical-evidence.md
    - firmware/build/xmas_button.bin
    - app/build/app/outputs/flutter-apk/app-release.apk
  modified: []

key-decisions:
  - "Use the exact inspected arm64 release APK and hash-verified firmware image for one locked/offline physical run."
  - "Treat first-audible timing as qualitative because no numeric or instrumented timing was supplied."

patterns-established:
  - "Bind device evidence to exact local and installed artifact hashes and signer identity."
  - "Keep user-observed outcomes distinct from command telemetry when event-to-command timing is not synchronized."

requirements-completed: [HW-01, BLE-02, BLE-05, AUD-02]

# Coverage metadata (#1602)
coverage:
  - id: D1
    description: "Short, double, and long physical gestures control the connected locked phone."
    requirement: HW-01
    verification:
      - kind: manual_procedural
        ref: "docs/phase-02-physical-evidence.md#current-run-connection-and-gesture-observations"
        status: pass
    human_judgment: true
    rationale: "Physical button gestures and audible playback outcomes require user observation; available logs do not align every command to a specific gesture."
  - id: D2
    description: "Subscribed phone handles the three recognized command bytes during the physical run."
    requirement: BLE-02
    verification:
      - kind: manual_procedural
        ref: "docs/phase-02-physical-evidence.md#current-run-connection-and-gesture-observations"
        status: pass
    human_judgment: true
    rationale: "The user confirmed the gesture behaviors and scoped logs show subscription and supported bytes, but do not provide synchronized per-gesture counts."
  - id: D3
    description: "Malformed, unknown, and retired commands leave playlist state unchanged."
    requirement: BLE-05
    verification:
      - kind: unit
        ref: ".planning/phases/02-complete-three-command-control/02-01-SUMMARY.md#verification — :app:testDebugUnitTest, 11 tests passed"
        status: pass
    human_judgment: false
  - id: D4
    description: "Next, Stop, and ordered natural completion preserve playlist intent and return playback to the first track."
    requirement: AUD-02
    verification:
      - kind: unit
        ref: ".planning/phases/02-complete-three-command-control/02-01-SUMMARY.md#verification — :app:testDebugUnitTest, 11 tests passed"
        status: pass
      - kind: manual_procedural
        ref: "docs/phase-02-physical-evidence.md#reported-checks-and-evidence-limits"
        status: pass
    human_judgment: true
    rationale: "The user directly verified the locked/offline track progression and restart behavior."

# Metrics
duration: 56min
completed: 2026-11-30
status: complete
---

# Phase 02 Plan 02: Physical Three-Command Acceptance Summary

**The inspected arm64 release APK and hash-verified ESP32 image were staged on the target devices, and the user verified the locked/offline three-command playlist flow through natural completion and restart.**

## Performance

- **Duration:** approximately 56 minutes, including the physical acceptance checkpoint
- **Started:** 2026-11-30T18:20:49Z (prior plan completion state timestamp; exact task start was not separately captured)
- **Completed:** 2026-11-30
- **Tasks:** 2
- **Files modified:** 3 plan outputs (firmware image, APK, and physical evidence record)

## Accomplishments

- Built `firmware/build/xmas_button.bin` with ESP-IDF 6.1.1 and one worker. Its SHA-256 is `167ba1a602a3797275407341f878cc0166510e6d62c181eecbab56d8fe147f45`.
- Built and inspected the arm64 release APK with one Gradle worker, a 1,536 MiB heap cap, 384 MiB metaspace cap, and in-process Kotlin compilation. Its SHA-256 is `8216fc0052430012f687d0e88cd2881fee928c9b0753a9a1ce17bca47b7fef8c`. The embedded manifest has no INTERNET permission, identifies the existing package, and declares a non-exported `ReadinessService` with connected-device and media-playback foreground types. Both raw audio payloads and the embedded rights record match their source hashes.
- Flashed the verified ESP32-D0WDQ6 revision 1.0 using the existing generated flash arguments. Esptool verified the bootloader, partition table, and application image writes. No erase or rebuild occurred.
- Installed the same release APK in place on the SM-G955W using `adb install -r`. The installed APK hash and signer match the inspected release; the package data directory, first-install time, and granted location permission remained unchanged.
- The user confirmed the connected short/double/long controls and the locked/offline playlist checklist. The user then verified natural completion from Jingle Bells to Deck the Halls, stopping after the final track, and restarting Jingle Bells with a short press. The evidence record keeps timing and event-to-command correlation limitations explicit.

## Task Commits

1. **Task 1: Build and inspect the acceptance artifacts** — no task-scoped commit; the build outputs are generated and ignored. The pre-device checkpoint record was committed as `e40bd79`.
2. **Task 2: Operate the three gestures and record physical evidence** — `b74e2bf` (acceptance evidence) and `a9fa838` (final natural-completion result).

The required commit ledger measures 11 commits from `87562a41c12cc11e37076f183e06a06d9fec462a` through `a9fa8388232a955e94262319d517a2faa8de8fbe`. That range includes the pre-device checkpoint, the parallel artifact-pipeline merge history, and the separate app-test workflow commit. The GSD evaluation-scope check identifies the two scoped Task 2 evidence commits above.

## Files Created/Modified

- `docs/phase-02-physical-evidence.md` — exact staged artifact identities, release inspection, preserved app identity/data, user-confirmed locked/offline results, scoped log support, and evidence limitations.
- `firmware/build/xmas_button.bin` — ignored generated ESP32 image.
- `app/build/app/outputs/flutter-apk/app-release.apk` — ignored generated arm64 release APK.

## Decisions Made

- Preserved the Phase 1 package by updating in place with the same signer and confirming package-data and permission continuity.
- Recorded physical outcomes as user-confirmed, while keeping synchronized per-gesture command counts and numeric timing unknown.

## Deviations from Plan

None. The initial authorization and UART-access checkpoint was resolved before device staging. The plan's optional physical unsubscribe/reconnect queued-command exercise was not performed; this limitation is recorded in the evidence. Plan 02-01 production tests cover stale-session handling, malformed and retired command no-ops, callback cancellation, and playlist transitions.

## Issues Encountered

- Initial UART access was absent. Access was restored by the user before the authorized chip check and flash.
- The phone's clock was not suitable for publishing raw current-run timestamps. Device timestamps and raw logs are omitted; user-reported outcomes are distinguished from scoped command records.
- First-audible latency was described as immediate without a numeric measurement method or sample count.

## User Setup Required

None.

## Next Phase Readiness

Plan 02-02's physical acceptance is recorded against the exact inspected APK and flashed firmware hashes. Phase-level verification remains for the parent workflow. The optional physical unsubscribe/reconnect edge remains unexercised and is not represented as user-tested.

---
*Phase: 02-complete-three-command-control*
*Completed: 2026-11-30*

## Self-Check: PASSED

- The physical evidence record and both generated acceptance artifacts exist; the firmware and APK hashes match the recorded values.
- The inspected manifest remains free of `android.permission.INTERNET`, and the APK resource table contains both packaged tracks.
- Task evidence commits `b74e2bf` and `a9fa838` are ancestors of the current branch head.
- The user-confirmed natural-completion sequence and the unexercised optional physical reconnect edge are both represented accurately.
- Measured plan ledger values are `plan_head_before=87562a41c12cc11e37076f183e06a06d9fec462a`, `plan_head_after=a9fa8388232a955e94262319d517a2faa8de8fbe`, `commits=11`.
