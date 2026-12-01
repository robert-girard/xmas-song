---
phase: 02-complete-three-command-control
plan: 01
subsystem: ble-playback
tags: [esp-idf, nimble, android, kotlin, junit, mediaplayer, ble]

requires:
  - phase: 01-one-press-locked-playback-spike
    provides: [verified-active-low-button-input, readiness-service, ordered-offline-playlist]
provides:
  - "The stable protocol now supports only play/pause, Next, and Stop with unchanged GATT UUIDs."
  - "Firmware maps gestures into subscription-stamped FIFO notifications."
  - "One production Kotlin transport owns commands, playlist position, and async player transitions."
  - "JVM tests exercise the production transport and GATT command gate."
affects: [02-02-physical-acceptance, android-playback, ble-protocol]

actuals:
  tokens: 8933
  tasks: 2
  commits: 3
commits: 3
plan_head_before: 84aa86ee55f7f25dc600e18e264486b7c6e1d7a9
plan_head_after: aa34d5ab7eeef43acf025f4c4cd1891d1141dbc4

tech-stack:
  added: [junit-4.13.2-test-only]
  patterns:
    - "One main-looper transport owns desired playback state and generation-guarded player callbacks."
    - "Both Bluetooth notification overloads share current-session and characteristic validation before exact-byte dispatch."
    - "NimBLE drains immutable command records stamped with the connection and subscription generation."

key-files:
  created:
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt
    - app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt
  modified:
    - PROTOCOL.md
    - firmware/main/main.c
    - app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt
    - app/android/app/build.gradle.kts

key-decisions:
  - "Only 0x01, 0x02, and 0x04 remain supported; 0x03 and 0x05 are retired while both UUIDs and notify-only properties stay fixed."
  - "Use a one-shot BUTTON_LONG_PRESS_HOLD callback because the pinned component's BUTTON_LONG_PRESS_START path reads past its single callback entry."
  - "Keep Android BLE and playback ownership in ReadinessService, with pure Kotlin state logic behind an injected MediaPlayer port."
  - "Leave HW-01, BLE-02, BLE-05, and AUD-02 open until Plan 02-02 confirms physical gesture and locked-phone behavior."

patterns-established:
  - "A player transition increments a generation; stale prepared, completion, and error callbacks cannot supersede newer commands."
  - "Retired players are released, setup failures release partially created players, and release-triggered teardown prevents replacement creation."
  - "Long-press hold repeats are latched once per physical press and reset on the next press-down event."

requirements-completed: []

coverage:
  - id: D1
    description: "The physical button maps short, double, and long gestures to the three supported commands."
    requirement: HW-01
    verification:
      - kind: integration
        ref: "ESP-IDF v6.1.1: IDF_PY_BUILD_JOBS=1 idf.py build"
        status: pass
    human_judgment: true
    rationale: "The callback mapping compiles, but exact physical classification and one-action-per-gesture behavior require the KeeYees board run in Plan 02-02."
  - id: D2
    description: "Only 0x01, 0x02, and 0x04 are dispatched; malformed, unknown, and retired payloads are no-ops."
    requirement: BLE-05
    verification:
      - kind: unit
        ref: "PlaylistTransportTest#malformedUnknownAndRetiredPayloadsDoNotMutateTransport"
        status: pass
      - kind: unit
        ref: "PlaylistTransportTest#gattDispatcherRejectsStaleSessionAndWrongCharacteristic"
        status: pass
    human_judgment: true
    rationale: "The production dispatcher is covered locally; the expected physical command/action path with the locked phone remains for Plan 02-02."
  - id: D3
    description: "Next, Stop, ordered completion, wrap, and async supersession preserve playlist intent and position."
    requirement: AUD-02
    verification:
      - kind: unit
        ref: "app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt (11 tests)"
        status: pass
    human_judgment: true
    rationale: "Local fake-player tests prove transport state behavior; real MediaPlayer and locked-phone playback are reserved for Plan 02-02."
  - id: D4
    description: "Each queued firmware command is tied to the active connection and subscription generation."
    requirement: BLE-02
    verification:
      - kind: integration
        ref: "ESP-IDF v6.1.1: IDF_PY_BUILD_JOBS=1 idf.py build"
        status: pass
    human_judgment: true
    rationale: "The firmware queue and invalidation code compile; notification count, order, and stale-subscription behavior still need the physical BLE run."

duration: 56min
completed: 2026-11-30
status: complete
---

# Phase 02 Plan 01: Three-Command Control Summary

**Play/pause, Next, and Stop now flow through unchanged notify-only GATT identifiers into a generation-guarded Android playlist owner.**

## Performance

- **Duration:** 56 min
- **Started:** 2026-11-30T17:20:00Z
- **Completed:** 2026-11-30T18:16:25Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments

- Updated `PROTOCOL.md`, firmware, and Android together so only `0x01` Play/Pause, `0x02` Next, and `0x04` Stop remain; service UUID, characteristic UUID, and notify-only shape are unchanged.
- Replaced the firmware's single pending bit with a FIFO of immutable `{command, conn_handle, generation}` records, with revalidation before notify and queue invalidation before subscription-generation changes.
- Added a production Kotlin transport and a shared decoder gate used by both `BluetoothGattCallback` overloads. Commands work during preparation; newer Next/Stop intent retires stale callbacks; paused/idle Next stays silent; the last completion cues track one.
- Added test-only JUnit 4.13.2 and 11 deterministic tests against the same production transport used by the Android service.

## Task Commits

1. **Task 1: Trace one Next gesture through the accepted BLE and playback owners** — `3980ec4` (`feat(02-01): wire three button commands through playback`)
2. **Task 2 RED: Add production playlist transport tests** — `8891df5` (`test(02-01): add production playlist transport tests`)
3. **Task 2 GREEN: Guard gesture and playback lifecycle** — `aa34d5a` (`fix(02-01): guard gesture and playback lifecycle`)

**Measured plan commits:** 3, from `84aa86ee55f7f25dc600e18e264486b7c6e1d7a9` through `aa34d5ab7eeef43acf025f4c4cd1891d1141dbc4`.

## Files Created/Modified

- `PROTOCOL.md` — documents the three supported bytes and retired values.
- `firmware/main/main.c` — queues commands in FIFO order, stamps subscription identity, and maps component gestures to commands.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt` — production command decoder, state owner, player port, and shared GATT dispatch gate.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` — adapts MediaPlayer and both notification overloads to the transport while keeping the current service as sole owner.
- `app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt` — 11 production transport, malformed-input, stale-session, ordering, and async-callback tests.
- `app/android/app/build.gradle.kts` — adds JUnit as a test-only dependency.

## Decisions Made

- Kept the connected-device service and ordered asset list unchanged; no Flutter UI or track-selection work was added.
- Used `BUTTON_LONG_PRESS_HOLD` with a press-down reset latch. The pinned Button 4.2.3 `BUTTON_LONG_PRESS_START` implementation indexes beyond the one registered callback after it fires. With the existing 1,500 ms long-press threshold and 20 ms repeat interval, the first hold callback arrives at approximately 1,520 ms; physical timing remains unverified.
- Cleared queued records before publishing a new subscription generation so a valid new-generation command cannot be erased in a reset/publish race.
- Preserved the latest play intent when a delayed completion arrives after pause, and made every preparation transition re-arm its existing timeout.

## TDD Gate Compliance

- **RED:** The production JUnit run executed 10 tests; 8 passed and 2 failed on the expected semantic assertions: a `prepareAsync()` failure did not release its player, and release-triggered service teardown still allowed a replacement player to be created. The target tests executed and failed on those assertions; this run used a direct Kotlin/JUnit runner because the host was under memory pressure.
- **GREEN:** The project Gradle task `:app:testDebugUnitTest` passed and its XML report recorded 11 tests, 0 failures, 0 errors, and 0 skipped.
- Added a paused-completion regression during GREEN; all 11 tests passed against the production transport.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Avoided the pinned component's unsafe long-press-start callback path**
- **Found during:** Task 2 (gesture callback review)
- **Issue:** Button 4.2.3 can read past its callback array after `BUTTON_LONG_PRESS_START` invokes the only registered callback.
- **Fix:** Registered `BUTTON_LONG_PRESS_HOLD` instead, with a one-shot latch reset on `BUTTON_PRESS_DOWN`.
- **Files modified:** `firmware/main/main.c`
- **Verification:** ESP-IDF build passed; physical gesture timing remains assigned to Plan 02-02.
- **Committed in:** `aa34d5a`

**2. [Rule 1 - Bug] Closed a valid-command loss race when enabling a subscription**
- **Found during:** Task 2 (firmware queue review)
- **Issue:** Resetting the queue after publishing the new active subscription could discard a command already stamped with the new generation.
- **Fix:** Reset old queue contents before publishing the new generation; stale records racing the reset are still rejected by generation checks.
- **Files modified:** `firmware/main/main.c`
- **Verification:** ESP-IDF build passed; the queue invalidation code remains pending physical BLE confirmation.
- **Committed in:** `aa34d5a`

**3. [Rule 1 - Bug] Released players on setup failure and stopped reentrant replacement creation**
- **Found during:** Task 2 (RED tests)
- **Issue:** A thrown `prepareAsync()` leaked the candidate player, and a release error could synchronously dispose the service while `prepareCurrent()` continued creating another player.
- **Fix:** Release failed candidates, stop transition work after generation changes, and preserve the original MediaPlayer setup exception if cleanup also fails.
- **Files modified:** `PlaylistTransport.kt`, `ReadinessService.kt`
- **Verification:** Both targeted RED assertions passed in the 11-test Gradle suite; updated service adapter also compiled against Android 36, generated app resources, and AndroidX core.
- **Committed in:** `aa34d5a`

**4. [Rule 1 - Bug] Preserved pause intent when completion callback delivery is delayed**
- **Found during:** Task 2 (async boundary review)
- **Issue:** A non-final completion callback set playback intent to playing even if Pause had already been processed.
- **Fix:** Leave the latest intent unchanged when moving to the next track; add a paused-completion regression.
- **Files modified:** `PlaylistTransport.kt`, `PlaylistTransportTest.kt`
- **Verification:** `:app:testDebugUnitTest` passed all 11 tests.
- **Committed in:** `aa34d5a`

**5. [Rule 2 - Missing critical behavior] Re-armed the preparation timeout for every track transition**
- **Found during:** Task 2 (service adapter review)
- **Issue:** The prior timeout only covered the initial preparation, so later Next/Stop transitions could remain in Preparing indefinitely.
- **Fix:** Arm the existing 15-second timeout whenever the transport enters PREPARING; keep service promotion/notification exceptions on the existing failure path.
- **Files modified:** `ReadinessService.kt`
- **Verification:** Android compile and Gradle JVM suite passed.
- **Committed in:** `aa34d5a`

**Total deviations:** 5 auto-fixed (4 Rule 1 bugs, 1 Rule 2 missing critical behavior).
**Impact on plan:** All changes directly protect command ordering, input/session validity, and async playback correctness; no product scope was added.

## Verification

- `source /home/robert/.espressif/tools/activate_idf_v6.1.1.sh && cd firmware && IDF_PY_BUILD_JOBS=1 idf.py build` — passed after the final queue and gesture fixes; produced `firmware/build/xmas_button.bin`.
- `cd app/android && ./gradlew --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx768m -XX:MaxMetaspaceSize=384m" -Pkotlin.compiler.execution.strategy=in-process :app:testDebugUnitTest` — passed, 11 tests executed, 0 failures.
- Direct Kotlin compiler check of `PlaylistTransport.kt` and `ReadinessService.kt` against Android 36, current generated resources, and AndroidX core — passed.
- `git diff --check` — passed before the task implementation commit.
- No hardware, ADB, install, flash, release APK build, or physical playback verification was performed. The existing Phase 1 release APK was preserved.

## Known Stubs

- `app/android/app/build.gradle.kts:36` — generated-template TODO for production release signing remains pre-existing; this demo continues to use the existing debug signing configuration, outside this plan's scope.

## Issues Encountered

- Initial host headroom was low and swap was full. Tests were first run with a 256 MiB direct Kotlin compiler and 128 MiB JUnit JVM; after available RAM recovered, the official Gradle test task passed with a 768 MiB Gradle heap and in-process Kotlin compilation.
- Gradle reports existing Android Gradle Plugin/Kotlin DSL deprecation warnings. They are unrelated to this plan's changes.

## User Setup Required

None.

## Next Phase Readiness

Plan 02-02 can verify short, double, and long gestures on the KeeYees board, check exactly one notification/action per gesture, and exercise the exact inspected Android app build while locked on the Samsung. HW-01, BLE-02, BLE-05, and AUD-02 remain unchecked until that physical acceptance is recorded; this plan's automated tests do not establish hardware or locked-phone behavior.

---
*Phase: 02-complete-three-command-control*
*Completed: 2026-11-30*

## Self-Check: PASSED

- Task commits `3980ec4`, `8891df5`, and `aa34d5a` are ancestors of the current branch head.
- All planned created files exist, the measured plan commit count is 3, and the current diff is clean.
