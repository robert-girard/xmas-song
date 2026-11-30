# Phase 02: Complete Three-Command Control - Pattern Map

**Mapped:** 2026-11-30
**Files analyzed:** 6 anticipated paths
**Tracked source analogs found:** 4 / 6 (2 partial; new Kotlin test seam has no existing native-test analog)

## File Classification

| New/Modified File | Role | Data Flow | Closest tracked analog | Match quality |
|---|---|---|---|---|
| `PROTOCOL.md` | config / protocol contract | transform | `PROTOCOL.md` lines 3-21; Phase 1 precedent `.planning/phases/01-one-press-locked-playback-spike/01-PATTERNS.md` lines 32-46 | exact contract |
| `firmware/main/main.c` | controller | event-driven | `firmware/main/main.c` lines 35-44, 89-163, 257-293 | role-match; current queue representation is single-command only |
| `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` | service | event-driven / request-response | same service lines 37-50, 164-233, 235-303, 320-415 | exact owner; playlist logic needs extension |
| `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt` (optional extraction) | service / model | event-driven / transform | `ReadinessService.kt` lines 218-289 | partial; pure Kotlin state owner does not exist yet |
| `app/android/app/src/test/.../PlaylistTransportTest.kt` | test | event-driven / transform | none for native code; `app/test/readiness_status_test.dart` lines 10-55, 64-195 is Flutter-channel UI testing only | no direct analog |
| `docs/phase-01-physical-evidence.md` (update if Phase 2 evidence is recorded) | test / verification evidence | batch | same file lines 1-36 | exact evidence format |

## Pattern Assignments

### `PROTOCOL.md` (protocol contract, transform)

**Analog:** Existing `PROTOCOL.md` (tracked; `git ls-files` verified). UUIDs and the one-byte notify contract remain fixed at lines 3-10 and 19-21. The current command table is lines 11-17.

Revise the table to keep only `0x01` Play/pause, `0x02` Next, and `0x04` Stop. State that retired `0x03`/`0x05`, unknown values, and malformed payloads are ignored. Keep the UUIDs and notify-only/no-client-write contract unchanged. Update this contract and both implementation constants in the same commit. Phase 1's protocol assignment precedent is [01-PATTERNS.md](../01-one-press-locked-playback-spike/01-PATTERNS.md#protocolmd-protocol-contract-transform), lines 32-46.

### `firmware/main/main.c` (controller, event-driven)

**Analog:** `firmware/main/main.c` (tracked). Imports and project conventions: lines 1-19. Protocol constants and UUID byte initializers: lines 22-33. GATT is notify-only and rejects reads/writes: lines 49-79.

Current send path at lines 89-131 stamps/checks the subscribed connection and generation, then creates a one-byte mbuf and calls `ble_gatts_notify_custom`. Subscription reset advances the generation and clears pending work at lines 155-163. Button setup uses active-low configured GPIO, the existing button handle, and a single-click callback at lines 257-273; host startup/event registration is lines 275-293.

**Adaptation boundary:** `click_pending`/`click_conn`/`click_generation` (lines 39-41) represent only one pending event. Preserve the subscription generation validation and NimBLE host-queue send ownership, but use an ordered immutable command item per gesture so back-to-back single/double/long callbacks cannot overwrite or coalesce. Register `BUTTON_SINGLE_CLICK`, `BUTTON_DOUBLE_CLICK`, and the long-press event on the existing handle. Keep the current verified GPIO configuration.

### `ReadinessService.kt` (service, event-driven / request-response)

**Analog:** `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` (tracked). Imports and service-owned state: lines 1-50. Main-looper callback and GATT/session identity check: lines 147-175 and `current(token, g)` at line 303. CCCD success gates audio preparation: lines 198-204. Both notification callback overloads validate current GATT and characteristic and copy bytes before dispatch: lines 206-215.

Current command parser at lines 218-233 requires prepared state and one byte, but accepts only Play/Pause. Extend it to fail closed for anything other than the three current bytes, routing accepted commands to the one playlist owner. Existing async playlist baseline is `prepareAudio` at lines 235-289: `onCompletion` advances and wraps to index zero (258-260), while `onPrepared` starts only when the captured intent requests it (263-282). Session teardown increments the session token and releases GATT/player resources at lines 312-335. Existing constants and UUIDs are grouped in the companion object at lines 384-398; remove the retired constants while retaining UUID values.

### `PlaylistTransport.kt` and native JVM tests (optional extraction)

**Closest owner:** `ReadinessService.kt` lines 218-289; there is no existing standalone Kotlin transport or native `src/test` tree. Keep commands, logical track index, desired play intent, current player identity/generation, and transitions owned by one serialized controller. Its player factory/port can isolate Android `MediaPlayer` operations so tests exercise the production decision logic. Research's concrete source-set and seam recommendation is `02-RESEARCH.md` lines 228-243: use `app/android/app/src/test/` and a minimal fake player; test supported/retired/malformed bytes, Next while playing/paused, wrap, Stop during pending preparation, stale callbacks, and completion boundaries. Do not rely on Dart-only tests as coverage of Kotlin transport behavior.

### `docs/phase-01-physical-evidence.md` (verification evidence, batch)

**Analog:** `docs/phase-01-physical-evidence.md` (tracked), lines 1-18 for report metadata and device/run identity, lines 20-30 for packaged assets and historical-versus-current evidence boundaries, and lines 32-36 for verdict and limitations. Preserve the explicit distinction between user-estimated timing and instrument-measured timing, and do not use Phase 1 observations as proof of the three Phase 2 gestures. Record Phase 2 physical gesture/notification/action outcomes, locked Samsung result, timing method, and unresolved limitations if this document is extended.

## Shared Patterns

### Protocol and input validation

**Sources:** `PROTOCOL.md` lines 3-21; `ReadinessService.kt` lines 206-219. Preserve the same UUIDs and one-byte notify payload. On Android, check active service session/GATT and characteristic, then exact length and supported value before any playback state changes. Unknown, malformed, and retired commands are no-ops.

### Async lifecycle and stale work

**Sources:** firmware `main.c` lines 35-44, 89-163; Android service lines 164-215, 235-289, 303, 320-335. Keep NimBLE work on its event queue and bind sends to the captured subscription generation. Keep player transitions serialized and invalidate prior work when Stop/Next supersedes an in-flight prepare; only the current player/generation may apply callbacks.

### Physical evidence format

**Source:** `docs/phase-01-physical-evidence.md` lines 1-36. Identify the exact board and handset, separate current-run evidence from historical context, and state timing provenance and evidence limits explicitly.

## No Direct Analog Found

| File | Reason |
|---|---|
| `app/android/app/src/test/.../PlaylistTransportTest.kt` | No Android native test source set or Kotlin transport tests exist. `app/test/readiness_status_test.dart` tests Flutter readiness-channel/UI behavior, not the production Kotlin command or playlist logic. Use the production pure-Kotlin transport seam and a fake player as specified in `02-RESEARCH.md` lines 232-243. |

## Metadata

**Analog search scope:** tracked repository files (`git ls-files`); checked the existing Phase 1 pattern map, protocol contract, firmware, service, Flutter tests, Android Gradle configuration, and physical evidence record.
**Tracked source analogs:** `PROTOCOL.md`, `firmware/main/main.c`, `ReadinessService.kt`, `docs/phase-01-physical-evidence.md`.
**Pattern extraction date:** 2026-11-30.
