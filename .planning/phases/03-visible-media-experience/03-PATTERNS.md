# Phase 3: Visible Media Experience - Pattern Map

**Mapped:** 2026-12-01
**Files analyzed:** 7 likely touched files
**Analogs found:** 7 / 7

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|---|---|---|---|---|
| `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt` | service/model | event-driven, playback state transitions | same file | exact |
| `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` | service | event-driven BLE/player, notification output | same file | exact |
| `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt` | controller/bridge | request-response and native state events | same file | exact |
| `app/lib/main.dart` | component/screen | request-response and native state events | same file | exact |
| `app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt` | test | event-driven state transitions | same file | exact |
| `app/test/readiness_status_test.dart` (or a new media widget test) | test | request-response and state events | same file | exact |
| `.github/workflows/build-artifacts.yml` | config/CI | batch validation | same file | exact |

Phase research does not require a separate media-service dependency or second transport owner. Keep any new media-session logic alongside the existing service/transport ownership unless implementation evidence calls for a focused helper.

## Pattern Assignments

### `PlaylistTransport.kt` (service/model, event-driven)

**Analog:** `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt`

**State ownership and callbacks** (lines 3-10, 15-21, 40-46):

```kotlin
/** Platform-independent command and playlist state owner. All calls and player callbacks
 * are serialized by the owning service on its main looper. */
internal class PlaylistTransport(
    private val trackCount: Int,
    private val playerFactory: PlayerFactory,
    private val onChanged: (Snapshot) -> Unit = {},
    private val onError: (String) -> Unit = {},
) {
    internal data class Snapshot(val trackIndex: Int, val wantsPlayback: Boolean, val phase: Phase)
```

Extend this pure Kotlin seam for select/play/pause/retry and publish confirmed state through `onChanged`; keep the one transport authority and main-looper serialization. `prepareCurrent()` uses a generation token to ignore retired async callbacks (lines 102-123, 135-155). Keep errors reported via `onError`, and use its guarded player release/prepare handling (lines 157-183). Existing Next preserves `wantsPlayback` by preparing the new index without resetting intent (lines 81-84); Stop resets index and intent (lines 86-90).

### `ReadinessService.kt` (service, event-driven BLE/player/notification)

**Analog:** `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt`

**Player construction and state observer** (lines 55-109):

```kotlin
transport = PlaylistTransport(
    trackCount = trackResourceIds.size,
    playerFactory = PlaylistTransport.PlayerFactory { trackIndex, callbacks ->
        val mediaPlayer = MediaPlayer()
        mediaPlayer.setOnErrorListener { _, what, extra ->
            callbacks.failed("Audio preparation failed ($what/$extra)")
            true
        }
        mediaPlayer.setOnPreparedListener { callbacks.prepared() }
        mediaPlayer.setOnCompletionListener { callbacks.completed() }
        // Configure resource-backed source, then adapt MediaPlayer to Player.
    },
    onChanged = { snapshot -> /* readiness/notification follows transport phase */ },
    onError = { message -> fail(message) },
)
```

Use the same service to own the `MediaSession`, its callback routing, and the existing notification ID. Current foreground promotion is split by type: BLE gets `CONNECTED_DEVICE` at start (lines 158-165); active playback adds `MEDIA_PLAYBACK` (lines 290-295). The notification builder and update seam are lines 357-378. Maintain one ongoing readiness notification while media is inactive and update the same ID/style while playing; do not stop the service when hiding media controls because it also owns BLE.

**Error/lifecycle pattern:** Service failures log, dispose session resources, publish `Error`, then stop the service (lines 311-317); `disposeSession()` closes GATT and disposes transport (319-332). Keep media deactivation separate from this teardown path. Manifest already declares both service types and permissions at `app/android/app/src/main/AndroidManifest.xml:7-10,37-40`.

### `MainActivity.kt` (controller/bridge, request-response and events)

**Analog:** `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt`

**Method-channel conventions** (lines 23-45):

```kotlin
val channel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
channel.setMethodCallHandler { call, result ->
    when (call.method) {
        "environment" -> result.success(environment())
        "start" -> startReadiness(result)
        "snapshot" -> result.success(ReadinessService.snapshot())
        else -> result.notImplemented()
    }
}
ReadinessService.observer = { state -> main.post { channel.invokeMethod("stateChanged", state) } }
```

Add app transport methods in this `when`, validate/cast arguments at the bridge, and return native snapshots. Continue posting service-to-Flutter events onto the main handler; `ReadinessService.snapshot()` currently returns only readiness status/detail, so extend it as a composite native snapshot without making Flutter infer player state.

### `main.dart` (component/screen, request-response and events)

**Analog:** `app/lib/main.dart`

**Channel and native-state acceptance** (lines 5, 42-74):

```dart
const _channel = MethodChannel('xmas_button/readiness');
...
_channel.setMethodCallHandler(_handleNativeCall);
...
if (!mounted || state['status'] is! String || state['detail'] is! String) return;
_nativeRevision++;
setState(() { _state = state; });
```

Extend the snapshot/state-event handling to consume one native composite readiness/player snapshot; avoid optimistic song/play state. For the page shell, copy the constrained, scrollable Material 3 layout and `Card` usage at lines 373-418. Keep Android system chrome, existing seed theme (13-20), and accessible native Material controls. The UI contract places readiness, transport, then ordered selectable song rows; Play availability must follow native preparation state.

### `PlaylistTransportTest.kt` (test, event-driven transitions)

**Analog:** `app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt`

Tests instantiate `PlaylistTransport` with a `FakeFactory`, trigger callbacks explicitly, then assert snapshots and player call counts (lines 9-34). Follow that deterministic pattern for selected-track transitions, retry after prepare failure, inactive/active media-state mapping, and Android callback dispatch. The fake captures callbacks and can emulate prepare/release errors (lines 225-259); no Android device is needed for transport logic.

### `readiness_status_test.dart` (test, request-response and events)

**Analog:** `app/test/readiness_status_test.dart`

**Channel mocking and event injection** (lines 7-8, 19-55, 187-195):

```dart
TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
  ..setMockMethodCallHandler(_readiness, (call) async {
    switch (call.method) {
      case 'snapshot': return snapshotResult!();
      case 'start': return startResult;
      default: return null;
    }
  });
...
await messenger.handlePlatformMessage(
  _readiness.name,
  _readiness.codec.encodeMethodCall(MethodCall('stateChanged', state)),
  null,
);
```

Extend the mock channel responses and emit composite snapshots to test selected semantics, loading/disabled Play, native errors, and rejected retry fallback. Preserve setup permission tests in `app/test/setup_permissions_test.dart` when altering the current setup screen.

### `.github/workflows/build-artifacts.yml` (config/CI, batch)

**Analog:** `.github/workflows/build-artifacts.yml`

The existing PR job resolves Flutter dependencies, runs `flutter test --concurrency=1`, builds the Android arm64 release APK, then runs `./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest` (`:75-99`). Add no new test command if these suites cover the Phase 3 work; this CI is already the validation path described in research.

## Shared Patterns

### One native state owner

**Sources:** `PlaylistTransport.kt:3-10,40-46`; `ReadinessService.kt:55-109`; `MainActivity.kt:23-45`
**Apply to:** app controls, physical button commands, Android media callbacks, Flutter rendering.

Route every playback input through `PlaylistTransport`, then publish resulting snapshots to both `MediaSession` and Flutter. Keep readiness/connection lifetime independent of whether the media session is active.

### Asynchronous confirmation and stale-result protection

**Sources:** `PlaylistTransport.kt:102-123,135-155`; `main.dart:60-94`
**Apply to:** player prepare/select/retry and snapshot refreshes.

The transport generation rejects callbacks from replaced players; Flutter's request/revision counters reject stale snapshot results. Preserve both guards as the UI and native callback surface expand.

### Validation and failures

**Sources:** `MainActivity.kt:66-110`; `PlaylistTransport.kt:54-64,160-183`; `main.dart:113-148`
**Apply to:** channel arguments, playback commands, player failures.

Reject malformed bridge arguments before dispatch; transport validates one-byte protocol commands and guards player operations. Keep native failure detail in the confirmed snapshot and allow recoverable preparation retry through the same transport.

## No Analog Found

None for the anticipated Phase 3 files. Android `MediaSession` integration itself has no existing implementation; its framework-specific API usage must follow `03-RESEARCH.md`, while lifecycle and playback ownership follow the service/transport analogs above.

## Metadata

**Analog search scope:** tracked `app/lib/`, `app/android/app/src/{main,test}/`, `app/test/`, `.github/workflows/`
**Files scanned:** 8 relevant implementation, test, manifest, and CI files
**Pattern extraction date:** 2026-12-01
