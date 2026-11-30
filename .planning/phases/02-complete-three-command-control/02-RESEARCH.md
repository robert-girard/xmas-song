# Phase 02: Complete Three-Command Control - Research

**Researched:** 2026-11-30
**Domain:** ESP-IDF GPIO gestures, NimBLE GATT notifications, Android BLE callback handling, and native MediaPlayer playlist transitions
**Confidence:** HIGH for local versions and current code; MEDIUM for Android lifecycle guidance from official documentation; physical results remain to be repeated for the three gestures.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- **D-01** Keep the verified active-low BOOT button on GPIO0 of the KeeYees board. Use short press for play/pause, double press for Next, and long press for Stop. Validate one command and one matching action per gesture on the physical board and locked Samsung.
- **D-02** The three supported command values are `0x01` for play/pause, `0x02` for Next, and `0x04` for Stop. Previous and shuffle are out of scope. Treat their existing byte values, `0x03` and `0x05`, as retired. Ignore them along with unknown or malformed notifications. Update protocol documentation and the two implementations in the same commit when retiring those commands.

### Playlist behavior

- **D-03** The app controls the bundled track order. Natural completion advances to the next track in order while playing. Completion of the last track stops playback and cues the beginning of the first track.
- **D-04** Long-press Stop halts playback and returns the playlist to the beginning of the first track. The next play action starts there.
- **D-05** Double-press Next selects the beginning of the next track and wraps from the last to the first. If playback was active, play the selected track. If playback was paused or otherwise idle, cue the selected track silently. The subsequent play action starts that track.

### the agent's Discretion

Choose debounce and gesture timing, and verify that distinguishing short from double presses supports the existing response target. Preserve the native service as the owner of BLE readiness and playback.

### Deferred Ideas (OUT OF SCOPE)

Selecting a track in the app is Phase 3 work.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| HW-01 | The debounced BOOT button recognizes three distinct gestures. Short press toggles play/pause, double press skips forward, and long press stops. | Pin the existing GPIO/button component and implement the three callback-to-command mappings; preserve the 180 ms single/double decision interval and test one byte per gesture. |
| BLE-02 | A subscribed phone receives exactly one matching command byte per recognized gesture while connected. | Capture the subscribed connection and generation per gesture; enqueue every command in order and revalidate before one-byte NimBLE notification. |
| BLE-05 | The app ignores unknown, malformed, and retired commands without changing playback or playlist position. | Validate current GATT/session, characteristic, exact payload length, and only the three supported command values before dispatch. |
| AUD-02 | The three button commands toggle play/pause, skip to the next track, and stop. The app plays the bundled tracks in order. Stop and completion of the last track stop playback and return the playlist to its beginning for the next play action. | Keep command interpretation, track index, playback intent, and asynchronous MediaPlayer transitions in the one native service; test transition supersession and completion boundaries. |
</phase_requirements>

## Summary

Phase 2 is a focused extension of existing paths: the firmware already owns a debounced GPIO input and a notify-only NimBLE characteristic, while `ReadinessService` already owns the GATT session and one asynchronous `MediaPlayer` for the two bundled tracks. [VERIFIED: `firmware/main/main.c:20-44,246-265`; `ReadinessService.kt:28-40,156-160,235-289`]

Keep those owners and their current protocol UUIDs. Add the two gestures and command routing in firmware, retire Previous and Shuffle in the protocol and both code sides in one commit, then make playlist transitions a serialized native state machine. [VERIFIED: `PROTOCOL.md:6-17`; `02-CONTEXT.md:18-29`]

The installed build uses ESP-IDF 6.1.1 and locked `espressif/button` 4.2.3. Its current Kconfig defaults make a short click wait 180 ms after release to distinguish it from a double click; long press begins at 1,500 ms. [VERIFIED: `firmware/dependencies.lock:26-31`; `firmware/sdkconfig:4035-4041`; `firmware/managed_components/espressif__button/iot_button.c:175-196`]

This cutoff adds bounded gesture-recognition delay to the one-second connected response target; whether its feel and first-audible latency are acceptable needs physical confirmation. [ASSUMED]

**Primary recommendation:** Preserve the existing pinned component and native service; stamp and queue one BLE command per recognized gesture, and implement playback with explicit track index, desired play state, and player-generation checks so delayed callbacks cannot override a newer Next or Stop.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| BOOT debounce and gesture recognition | Firmware / GPIO | — | `espressif/button` recognizes physical input gestures before command mapping. |
| Command bytes and notify session | Firmware / NimBLE GATT | Android service | Firmware owns notification emission; Android consumes only notifications from its active GATT instance. |
| Playlist position and playback transitions | Android native service | Bundled Android raw assets | The existing `ReadinessService` owns `MediaPlayer`; Flutter is not the transport or playback owner. |
| Physical locked-phone acceptance | Board + Android device | Serial/service logs | Only a real board press and target handset confirm gesture timing, notification, lock-screen audio, and perceived response together. |

## Project Constraints (from AGENTS.md)

- Firmware uses ESP-IDF and NimBLE; retain the locally verified `espressif/button` component rather than replacing it with an unverified component or hand-built debounce FSM. [VERIFIED: `firmware/main/idf_component.yml:1-2`, `firmware/dependencies.lock:1-31`]
- Preserve native Android foreground-service ownership for background operation and playback. Phase 1 records the architecture as confirmed on Samsung SM-G955W / Android 9. [VERIFIED: `docs/phase-01-physical-evidence.md:10-18,32-36`]
- Keep protocol documentation, firmware, and Android command handling in sync when retiring command values. [VERIFIED: `PROTOCOL.md:3-4,11-21`]
- Commit lockfiles and reproducibility inputs; keep generated files and machine-specific configuration out of version control. [VERIFIED: `firmware/dependencies.lock:1-31`, `app/pubspec.lock`]
- Keep the existing rights-documented bundled tracks and their license record; do not introduce large audio files into Git. [VERIFIED: `docs/phase-01-physical-evidence.md:20-24`]
- Work through GSD workflow entry points before repository edits; this research was dispatched by the Phase 2 GSD planning workflow. [VERIFIED: `AGENTS.md:154-164`]

## Standard Stack

### Core

| Technology | Version | Purpose | Why Standard |
|------------|---------|---------|--------------|
| ESP-IDF | 6.1.1, target `esp32` | Firmware and bundled NimBLE host | Exact local SDK is pinned in the component lock and matches the completed Phase 1 firmware. [VERIFIED: `firmware/dependencies.lock:26-31`] |
| ESP-IDF NimBLE host | Bundled with ESP-IDF 6.1.1 | GATT server notifications | Existing service already uses NimBLE and the project's notify-only protocol. Keep the current event-queue send boundary. [VERIFIED: `firmware/main/main.c:89-151`] |
| `espressif/button` | 4.2.3 locked | GPIO debouncing, single/double/long recognition | It is already locally resolved for `esp32`; the public v4.2.3 registry documents these event types. [VERIFIED: `firmware/dependencies.lock:2-21`; CITED: https://components.espressif.com/components/espressif/button/versions/4.2.3/readme] |
| Android platform APIs | min API 28; compile/target SDK 36 | `BluetoothGattCallback`, foreground service, `MediaPlayer` | These native APIs are already the implemented and physically accepted architecture. [VERIFIED: `app/android/app/build.gradle.kts:7-22`; `app/android/app/src/main/AndroidManifest.xml:37-40`] |

### Supporting

| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| Android `MediaPlayer` | platform API | Playback of existing packaged raw Ogg playlist | Keep as the one service-owned player; use async preparation and guard callbacks by player identity/generation. [VERIFIED: `ReadinessService.kt:235-289`; CITED: https://developer.android.com/media/platform/mediaplayer/state-resources] |
| Android `BluetoothGatt` | platform API | Receive the one-byte notification | Validate callback GATT identity and characteristic before dispatch; prefer the byte-array callback on API 33+, with the current compatibility overload for API 28. [CITED: https://developer.android.com/reference/android/bluetooth/BluetoothGattCallback] |

No new runtime package is needed for this phase. Existing app tests are Flutter tests, not coverage of the Kotlin command-to-player path. See **Verification Strategy** for a small native test seam.

## Architecture Patterns

### System Architecture Diagram

```text
Active-low BOOT on GPIO0
  -> espressif/button debounce + click classifier
       -> single: play/pause       -> 0x01
       -> double: Next             -> 0x02
       -> long: Stop               -> 0x04
  -> ordered command queue stamped with subscribed connection + generation
  -> NimBLE GATT notification (exactly one byte)
  -> active Android BluetoothGattCallback
  -> validate session + characteristic + payload length/value
  -> serialized native playlist controller
       -> MediaPlayer start/pause
       -> select wrapped next track, optionally play after prepareAsync
       -> stop and cue first track
  -> bundled track output; service remains owner while phone is locked
```

### Recommended Project Structure

Keep current project placement; likely changes are limited to:

```text
PROTOCOL.md
firmware/main/main.c                 # gesture registration and ordered notification queue
app/android/app/src/main/kotlin/.../ReadinessService.kt  # decode and route native commands
app/android/app/src/main/kotlin/.../PlaylistTransport.kt # optional pure Kotlin transport/state owner
app/android/app/src/test/...         # lightweight tests against the production transport owner
docs/                                # update demo acceptance instructions if needed
```

The transport helper is an optional extraction to enable deterministic tests; do not create a parallel playback owner.

### Pattern 1: Component events mapped to one queued notification

**What:** Register distinct single, double, and long-press callbacks on the existing GPIO handle. Translate each callback to exactly one supported protocol byte, capture the active connection and subscription generation at recognition time, and append a queue item. Drain items on the NimBLE host event queue in FIFO order; immediately before sending, discard items whose connection/generation is no longer subscribed. Do not represent multiple events with one `click_pending` Boolean.

**When to use:** Firmware callback and NimBLE host work run in different contexts; one event queue preserves BLE host ownership and order.

**Local API shape:** `iot_button_new_gpio_device(&button_config, &gpio_config, &button_handle)` and `iot_button_register_cb(button_handle, BUTTON_SINGLE_CLICK, NULL, callback, NULL)`; register the matching double-click and long-press-start event types. [VERIFIED: `firmware/main/main.c:257-269`; `firmware/managed_components/espressif__button/include/iot_button.h:35-43,101-107`; `button_gpio.h:20-53`]

Existing config quote: `CONFIG_BUTTON_SHORT_PRESS_TIME_MS=180` and `CONFIG_BUTTON_LONG_PRESS_TIME_MS=1500`. [VERIFIED: `firmware/sdkconfig:4039-4041`]

The event implementation emits `BUTTON_SINGLE_CLICK` for a one-press count and `BUTTON_DOUBLE_CLICK` for two only after the configured cutoff. [VERIFIED: `firmware/managed_components/espressif__button/iot_button.c:175-196`]

### Pattern 2: One serialized playlist state owner

**What:** Route all accepted notification commands and all player callbacks through one service-thread/controller. Keep `currentTrack`, `playIntent`, actual prepared/playing state, and a monotonically increasing transition/player token explicit. Do not reject every command behind the current `!prepared` guard: accept Next and Stop during preparation, and record Play/Pause intent for the current transition. On Next, compute the new index from the latest logical index, release or supersede the previous player, then `prepareAsync`; start the new player only if the current intent still says playing. On Stop, cancel/retire any pending transition and return to first-track, stopped intent. Ignore callbacks from retired player instances/tokens.

**When to use:** Next, Stop, natural completion, and pause can occur while the next asset is preparing. Android documents `Preparing` as a transient state where side-effect method behavior is undefined; a stopped player must be prepared again before restart. [CITED: https://developer.android.com/reference/android/media/MediaPlayer]

### Pattern 3: Fail-closed notification decode

**What:** In both Android callback overloads, first require the current GATT/session and expected characteristic UUID, then copy the bytes and require exactly one byte. Dispatch only the three supported values; return without touching playback or playlist position for retired, unknown, empty, or multi-byte values.

**When to use:** The transport payload is external input; command interpretation must have no fallback action.

Existing protocol quote (current source, to be revised atomically by implementation):

```text
| `0x01` | Play / pause toggle |
| `0x02` | Next song |
| `0x03` | Previous song |
| `0x04` | Stop |
| `0x05` | Shuffle on/off |
```

[VERIFIED: `PROTOCOL.md:11-17`]

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Debouncing, click-count recognition, long-press threshold | New ISR/timer gesture FSM | Locked Espressif Button 4.2.3 component | Already integrated and locally resolved; its classifier prevents single and double callbacks from both firing for one gesture. |
| BLE host scheduling | Direct GATT operations from button callback | NimBLE event queue plus a FIFO command queue | Keeps sends on the host task and preserves one notification per recognized gesture. |
| Playlist transition race handling | Independent scattered booleans and callback-local index changes | One serialized transport state owner with player-generation checks | `prepareAsync` and completion callbacks can arrive after a later command; Android documents invalid/undefined player-state calls. |
| Protocol compatibility | Duplicate, undocumented byte interpretations | `PROTOCOL.md` as shared source of truth; same-commit edits to firmware and Kotlin | Prevents mismatched button action and app action. |

**Key insight:** The subtle risk is event supersession, not decoding audio. Make playlist intent authoritative outside the transient `MediaPlayer` object; then callbacks can be safely treated as events that are valid only for their current generation.

## Common Pitfalls

### Pitfall 1: Immediate single-click action conflicts with double-click

**What goes wrong:** A single command fires on the first release, then the second click also fires Next.
**Why it happens:** Single click cannot be distinguished until the inter-click window expires.
**How to avoid:** Use the component's distinct single/double callbacks; keep the configured 180 ms window initially and verify timing on hardware before tuning.
**Warning signs:** One double press causes two notifications/actions, or single-press onset regresses beyond the accepted response target. [VERIFIED: `firmware/managed_components/espressif__button/iot_button.c:175-196`; `firmware/sdkconfig:4035-4041`]

### Pitfall 2: Event coalescing or stale connection sends

**What goes wrong:** Two recognized callbacks become one queued notification, or a command from a prior subscription reaches a new client.
**Why it happens:** Current firmware holds one `click_pending` bit and one captured command function; that representation is unsuitable for multiple command events.
**How to avoid:** Queue an immutable `{command, connection, subscriptionGeneration}` per event and check the same connection/generation on the NimBLE host task immediately before notify. Clear queued work when CCCD is disabled or the link ends. NimBLE's custom notification consumes its mbuf regardless of outcome. [VERIFIED: `firmware/main/main.c:35-44,89-151,155-163`; ESP-IDF 6.1.1 `components/bt/host/nimble/nimble/nimble/host/include/host/ble_gatt.h:894-907`]

### Pitfall 3: Calling player controls during async preparation

**What goes wrong:** IllegalStateException, stale track starts after Stop, or a previous completion overrides a newer selection.
**Why it happens:** `prepareAsync` leaves `MediaPlayer` in `Preparing`; Next/Stop or a completion can replace it before `onPrepared`.
**How to avoid:** Keep commands serialized, update logical state first, retire old player tokens, and let only the current player's callback apply captured track/start intent. Avoid `stop()` followed by immediate `start()` on the same player; stop requires preparation again. [CITED: https://developer.android.com/media/platform/mediaplayer/state-resources]

### Pitfall 4: Paused Next accidentally starts music

**What goes wrong:** Selecting next from paused/idle state plays the track unexpectedly.
**Why it happens:** A mutable `startOnPrepared` value is inferred from current player activity after preparation begins.
**How to avoid:** Snapshot desired playing state when accepting Next, but allow a later Play/Pause to update the current pending intent. Verify paused wrap (last to first) remains silent and the subsequent play starts at the selected index.

## Code Examples

Suggested decoder shape (names symbolic; source of truth is the protocol quote above):

```kotlin
private fun handleCommand(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, bytes: ByteArray) {
    if (!current(activeSession, gatt) || characteristic.uuid != CHARACTERISTIC_UUID) return
    if (bytes.size != 1) return
    when (bytes[0]) {
        PLAY_PAUSE -> transport.toggle()
        NEXT -> transport.next()
        STOP -> transport.stopAndCueFirst()
        else -> return
    }
}
```

Android API 33 supplies the notification value directly; the legacy callback should clone `characteristic.value` before dispatch. The current service already implements these two overloads and passes a main-looper `Handler` to `connectGatt`. [VERIFIED: `ReadinessService.kt:135-160,206-215`; CITED: https://developer.android.com/reference/android/bluetooth/BluetoothGattCallback]

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| One `0x01` click callback and one pending bit | Three component events plus one ordered command item per callback | Phase 2 | Each distinct gesture maps to one matching byte/action without lossy coalescing. |
| Player callback captures track index and auto-start flag | Explicit logical playlist state and generation-guarded callbacks | Phase 2 | Later commands win over stale asynchronous callbacks. |
| Treat `prepareAsync()` as if a ready player is immediately controllable | Respect `Preparing` until `onPrepared` | Android MediaPlayer state contract | Queue state intent; don't call side-effect methods while preparing. [CITED: https://developer.android.com/reference/android/media/MediaPlayer] |

## Verification Strategy

Nyquist validation is explicitly disabled in `.planning/config.json`; no `Validation Architecture` section is required. [VERIFIED: `.planning/config.json:16-25`]

Automated verification should reach the production Kotlin transport code, not only a Dart duplicate. Extract a small pure-Kotlin `PlaylistTransport` from the Android service and inject a minimal player port/factory. Add fast local JVM tests against that same production state owner; use the repository's Gradle app module. Android's documented local test source set is `app/android/app/src/test/`, and Android recommends it for fast tests where platform dependencies can be replaced with test doubles. [CITED: https://developer.android.com/studio/test/test-in-android-studio]

Minimum deterministic test cases:

1. Accept each of the three supported bytes exactly once; reject `0x03`, `0x05`, another unknown byte, zero-byte payload, and multi-byte payload with unchanged transport snapshot.
2. Play/pause toggle changes desired transport state once per valid command; repeated command delivery is not duplicated by an internal retry/queue.
3. Next while playing advances and starts only the selected track after preparation; Next while paused/idle advances silently. Verify wrap from last to first in both states.
4. Stop during pending prepare invalidates the old callback, leaves first track selected and stopped, and the next Play starts first track.
5. Two Next commands during preparation select the correct final track; Stop supersedes them; a stale natural-completion callback cannot advance/restart after a newer command.
6. Natural completion of a non-final track auto-advances and starts next; completion of last track stops and cues first.

This project has no Android `src/test` or `src/androidTest` tree or Android test dependency currently; existing `app/test/` cases cover Flutter permission/readiness UI only. [VERIFIED: file inventory of `app/android/app/src` and `app/test/`.] Keep the first test layer local/JVM and lightweight; only add the smallest test dependency required by the chosen runner, after checking existing Gradle dependencies. Physical acceptance remains required for actual GPIO classification, exactly one notification per gesture, locked Samsung playback, and single/double response timing; automated tests cannot establish those device properties. [CITED: https://developer.android.com/training/testing/instrumented-tests]

## Security Domain

`security_enforcement` is enabled and ASVS level 1 is configured. [VERIFIED: `.planning/config.json:50-52`]

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | No | No account or remote authentication in Phase 2. |
| V3 Session Management | Yes | Accept commands only from the active GATT instance and subscription/session generation; discard stale work. |
| V4 Access Control | Yes | Keep the Android readiness service non-exported and reject callbacks from stale sessions. [VERIFIED: `app/android/app/src/main/AndroidManifest.xml:37-40`; `ReadinessService.kt:303`] |
| V5 Input Validation | Yes | Require expected characteristic and exact one-byte payload; dispatch only supported commands. |
| V6 Cryptography | No | No cryptographic data or secret is introduced by this local BLE control phase. |

### Known Threat Patterns

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Malformed/unknown notification causes unintended control | Tampering | Fail-closed exact-length and supported-value parser; no mutation on reject. |
| Delayed command from closed connection acts in new session | Spoofing / Tampering | Bind queued item to connection and subscription generation; validate before sending and before Android dispatch. |
| Stale async player callback restarts after Stop | Tampering | Player identity/generation invalidation and a single serialized transport owner. |

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| ESP-IDF + component manager | Firmware configure/build/flash | Verified in project environment | ESP-IDF 6.1.1; button 4.2.3 locked | None for firmware changes; use the documented local SDK. |
| KeeYees ESP32-D0WDQ6 / BOOT GPIO0 | Physical gesture/notification acceptance | Previously verified | ESP32-D0WDQ6 rev 1.0 | None for HW-01 physical acceptance. |
| Samsung target phone | Locked-phone playback acceptance | Previously verified | SM-G955W / Android 9 API 28 | Emulator is insufficient for locked/OEM behavior. |
| Android SDK / Gradle | Kotlin compile and local JVM tests | Available in project environment | SDK 36; min API 28 | None. |

The Phase 1 acceptance record confirms the board and phone were used successfully; the Phase 2 gesture and transport behavior has not yet been physically exercised. Do not present historical Phase 1 logs as Phase 2 verification. [VERIFIED: `docs/phase-01-physical-evidence.md:10-18,26-34`]

## Sources

### Primary (HIGH confidence)

- Local `firmware/dependencies.lock`, `firmware/main/main.c`, `firmware/sdkconfig`, and the resolved component headers/source under `firmware/managed_components/espressif__button/` — exact SDK/API and current callback behavior.
- [`PROTOCOL.md`](../../../PROTOCOL.md), [`02-CONTEXT.md`](02-CONTEXT.md), [`REQUIREMENTS.md`](../../REQUIREMENTS.md), [`ReadinessService.kt`](../../../app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt), and [`phase-01-physical-evidence.md`](../../../docs/phase-01-physical-evidence.md) — contract, constraints, existing session/player ownership, and physical baseline.
- [Espressif Button 4.2.3 registry docs](https://components.espressif.com/components/espressif/button/versions/4.2.3/readme) — supported gesture events.
- [Android MediaPlayer state and resource management](https://developer.android.com/media/platform/mediaplayer/state-resources) and [MediaPlayer API](https://developer.android.com/reference/android/media/MediaPlayer) — async preparation and valid player-state transitions.
- [Android BluetoothGattCallback API](https://developer.android.com/reference/android/bluetooth/BluetoothGattCallback) — callback payload overloads and API 33 value argument.
- [Android local and instrumented tests](https://developer.android.com/studio/test/test-in-android-studio), [instrumented tests](https://developer.android.com/training/testing/instrumented-tests) — source sets and device-vs-local test boundary.

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | A 180 ms click classification interval gives a usable single-click response while keeping reliable double-click recognition. | Architecture Patterns / Common Pitfalls | User-perceived latency or double-click reliability may require a physical tuning checkpoint. |
| A2 | A pure Kotlin transport owner with a fake player port can exercise the production command/state logic without requiring Android framework behavior in each unit test. | Verification Strategy | If Android APIs leak into the reducer, further extraction or a small instrumented test is needed. |
| A3 | A minimal local JVM test dependency is acceptable if the Gradle module has no existing runner. | Verification Strategy | Keep it test-only and add a legitimacy/version check if selected; do not add a runtime dependency. |

## Resolved Planning Questions

1. **RESOLVED — Does the existing 180 ms inter-click window meet the desired short-press feel on the actual BOOT switch?**
   - What we know: single click is intentionally deferred until the second-click opportunity expires; config is 180 ms.
   - What's unclear: physical switch bounce/feel and actual actuation-to-first-audible latency under Phase 2.
   - Resolution: begin with the pinned default and record one single press plus one double press on the locked target phone; tune only if acceptance shows a problem.
2. **RESOLVED — Can the Android controller expose a narrow fake-player seam while leaving real MediaPlayer lifecycle in `ReadinessService`?**
   - What we know: no Android test source set exists and the current service creates `MediaPlayer` directly.
   - What's unclear: whether a pure Kotlin controller extraction is sufficient without broader service refactoring.
   - Resolution: test the production Kotlin state owner through a small seam; if test-only local code cannot reach the same command/state logic, use one focused instrumented test rather than duplicating the reducer in Dart.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — local locked SDK, component and Android source were read.
- Architecture: HIGH — follows locked Phase 2 decisions and existing service owners.
- Pitfalls: HIGH for component timing and MediaPlayer lifecycle; MEDIUM for untested target-device gesture feel.

**Research date:** 2026-11-30
**Valid until:** 2026-12-30 for the pinned local stack; physical acceptance is valid only for the tested hardware/software configuration.
