# Phase 03: Visible Media Experience - Research

**Researched:** 2026-12-01
**Domain:** Native Android media controls and Flutter app state
**Confidence:** MEDIUM

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

### Implementation decisions

#### Song selection

- **D-01** Tapping a song while paused or stopped cues the beginning of that song and waits for Play. Play from the app or a short press on the connected button starts the cued song.
- **D-02** Apply the same playback-state preservation as Phase 2 Next when a song is selected during playback. Switch to the selected song from the beginning and continue playing. This carries forward the existing transport behavior.
- **D-03** Keep the bundled order. Stop and natural completion of the last song return the playlist to the beginning for the next Play.

#### App layout

- **D-04** Show button connection status above the complete song list. Highlight the current or cued song in the list, including when paused or stopped. Use a visual treatment that distinguishes the selection and an accessible selected state.
- **D-05** Provide Stop in the app. It performs the same Stop and reset as the physical long press. Provide a way to play a cued song from the app.

#### Android media controls

- **D-06** During playback, show the current song and standard transport controls in Android's media notification and lock screen. Keep metadata and controls synchronized with playback changes from the app and the physical button.
- **D-07** Hide the Android media player when paused. Treat Stop and natural end of the playlist as inactive playback as well. Keep BLE readiness independent of media control visibility so a short press still works when locked.
- **D-08** Plan for Play/Pause and Next on Android's media surfaces. Stop is provided in the app and by the physical button. The planner should verify what the Android 9 demo device exposes and how newer Android versions display the controls.

### the agent's Discretion

Not specified in CONTEXT.md.

### Deferred Ideas (OUT OF SCOPE)

#### Deferred work

Automatic BLE recovery remains in Phase 4.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| BG-02 | While the media session is active, Android shows the current track and standard transport controls in its media notification and on the lock screen. | Native `MediaSession` state/metadata plus an attached `MediaStyle` foreground notification provide system-facing title, Play/Pause, and Next. API 28 and API 33+ need separate acceptance checks. |
| UI-01 | The app shows connection status, the current track, and the bundled song list. Selecting a track in the app changes the current playlist position. | Extend the existing Flutter platform channel to expose a native composite BLE/player snapshot and serialized select/play/pause/stop operations; render only native-confirmed snapshots. |
</phase_requirements>

## Summary

Keep BLE and playback under the existing Kotlin `ReadinessService` and `PlaylistTransport`; add one native Android media session and publish the app's confirmed player transitions to both the media session and Flutter through the existing method channel. Android's public media surfaces are consumers of this single native state owner, not a second player or a second transport state machine. [VERIFIED: `03-CONTEXT.md:21-34` decisions D-01–D-08; `ReadinessService.kt:37-45,55-109`; `MainActivity.kt:23-45`; `PlaylistTransport.kt:3-10,40-46`]

The service should promote to `connectedDevice` before its BLE scan and keep that type while the link is ready. When audio begins, update the same foreground notification to a `MediaStyle` notification with confirmed title, session token, and Play/Pause and Next actions, and promote the running service to include `mediaPlayback` on API 29+. When pause, Stop, final completion, or recoverable playback failure makes playback inactive, set the session inactive and replace the media presentation with the readiness notification while leaving the service and BLE connection running. Android 14 requires declared FGS types and type-specific permissions; the manifest and current runtime promotion already declare the two needed types and permissions. [CITED: [Android FGS type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required), [FGS service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [MediaSession API](https://developer.android.com/reference/android/media/session/MediaSession), [MediaStyle API](https://developer.android.com/reference/android/app/Notification.MediaStyle); VERIFIED: `ReadinessService.kt:129-164,290-295`; `AndroidManifest.xml:7-10,37-40`]

On API 28, system controls come from the notification's actions; on Android 13/API 33 and later they are derived from `PlaybackState` and available actions. Android 13+ media-session notifications are exempt from the `POST_NOTIFICATIONS` denial behavior, although ordinary FGS notices may be hidden from the notification drawer. So verify both media controls and the separate BLE readiness notification on a newer phone, and do not infer exact Samsung lock-screen presentation from emulator success. [CITED: [Android 13 media controls](https://developer.android.com/about/versions/13/behavior-changes-13), [mobile media surfaces](https://developer.android.com/media/implement/surfaces/mobile), [notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission)]

**Primary recommendation:** Keep one serialized native transport authoritative, expose composite readiness/player snapshots over the current Flutter channel, and map only confirmed native playback transitions into a framework `MediaSession` and one foreground `MediaStyle` notification. No additional Flutter audio or background-service package is needed for this phase. [VERIFIED: `MainActivity.kt:23-45`; `ReadinessService.kt:37-45,52-109`; `app/pubspec.yaml:9-20`]

## Project Constraints (from AGENTS.md)

- Keep Android on Flutter with an Android foreground service for background behavior; continue the current native Kotlin service ownership established by the phase context. [VERIFIED: `AGENTS.md:14`; `03-CONTEXT.md:55-61`]
- Keep `firmware/` and `app/` in the same repository and preserve reproducible build inputs and dependency lock files. Keep generated and machine-specific configuration out of version control. [VERIFIED: `AGENTS.md:16`]
- Keep the demo scope centered on the physical button controlling music on a locked phone with a repeatable build. [VERIFIED: `AGENTS.md:18`]
- Protocol changes, if discovered, require updating `PROTOCOL.md` and both implementations in the same commit. Phase 3's scope does not require a protocol change. [VERIFIED: `AGENTS.md:15`; `03-CONTEXT.md:9-12`]
- This task is planning research only; do not create application code or commits. [VERIFIED: orchestrator task instruction]

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| BLE readiness and button command handling | API / Backend (Android native service) | Browser / Client (Flutter status UI) | Existing Kotlin service owns GATT, and foreground service lifetime must remain independent of media visibility. |
| Playlist selection and transport state | API / Backend (Android native service) | Browser / Client (Flutter app controls) | `PlaylistTransport` already serializes playlist state and player callbacks; Flutter requests transitions and renders snapshots. |
| Android lock-screen and notification controls | API / Backend (Android native `MediaSession`) | Browser / Client (Flutter actions) | Android system UI sends native transport callbacks; Flutter is not alive or visible for lock-screen input. |
| Song list, selected row, and app controls | Browser / Client (Flutter Material) | API / Backend (native snapshot) | Flutter owns the visual list, while its selection and playback status must reflect the service's confirmed state. |

## Standard Stack

### Core

| Library / API | Version | Purpose | Why Standard |
|---------------|---------|---------|--------------|
| Kotlin Android service + `android.media.session.MediaSession` | Framework API 21+; project min SDK 28 | Publish metadata/state and receive system transport commands | Built-in Android API covers the project's Android 9 target and newer controls without transferring player ownership away from the existing service. Android documents one session as the normal model for a single app playback experience. The local build declares `minSdk = 28`. [CITED: [MediaSession API](https://developer.android.com/reference/android/media/session/MediaSession); VERIFIED: `app/android/app/build.gradle.kts:17-22`] |
| `android.app.Notification.Builder` / `Notification.MediaStyle` | Framework API available on the minimum SDK | Display a session-linked media notification on API 28 and keep BLE readiness visible | `ReadinessService` already uses `NotificationCompat`; the system can associate the media notification with the session token. Keep the same service notification ID and switch its style/content between media-active and BLE-readiness states. [CITED: [MediaStyle API](https://developer.android.com/reference/android/app/Notification.MediaStyle); VERIFIED: `ReadinessService.kt:33,357-378`] |
| Existing `MediaPlayer` + `PlaylistTransport` | Current project implementation | Decode bundled tracks and own the ordered transport state | Phase 2 tested the native transport path; keep one player owner and extend its transitions for selection and retry. [VERIFIED: `ReadinessService.kt:41-42,55-88`; `PlaylistTransport.kt:5-10,23-44`] |
| Existing Flutter `MethodChannel` + Material 3 | Flutter 3.50.1 / Dart 3.14.0 locally | Send app transport requests and display native snapshots in the song-list UI | The app already receives native state changes and polls native snapshots; this preserves the chosen native ownership. [VERIFIED: `MainActivity.kt:23-45`; `main.dart:5,43-95`; `03-UI-SPEC.md` Design System] |

### Supporting

| Library / API | Version | Purpose | When to Use |
|---------------|---------|---------|-------------|
| `android.media.AudioManager` / `AudioFocusRequest` | API 26+ request API; API 28 device is the primary target | Respect other audio and call interruptions | Request focus just before confirmed playback, handle loss by pause/duck, and abandon after Stop/final end. Android 12+ enforces more focus behavior; target API 35+ also requires a foreground or top app for focus requests. [CITED: [Manage audio focus](https://developer.android.com/media/optimize/audio-focus)] |
| Android `MediaMetadata` and `PlaybackState` | Framework API 21+ | Publish current title and available actions | Refresh metadata after selection/Next only when native preparation/start confirms the selected item; reflect state/actions on every transition. On API 33+, use state and action bits as the source for control slots. [CITED: [Android 13 media controls](https://developer.android.com/about/versions/13/behavior-changes-13), [MediaSession API](https://developer.android.com/reference/android/media/session/MediaSession)] |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Framework `MediaSession` owned by current Kotlin service | A separate Media3/Flutter audio handler stack | A second player/service ownership layer would duplicate the current native `MediaPlayer` and BLE lifecycle. Keep the native stack selected in project context for this phase. |

**Installation:** No package installation is required. The current Flutter declarations are `permission_handler: ^13.0.2`, `flutter_test: sdk: flutter`, `flutter_lints: ^6.0.0`, and `permission_handler_android: 13.0.1` under `dependency_overrides`; the Android module declares `testImplementation("junit:junit:4.13.2")`. Keep these dependencies unchanged unless the implementation discovers that the already-used AndroidX notification classes are unavailable at compile time. [VERIFIED: `app/pubspec.yaml:9-20`; `app/android/app/build.gradle.kts:43-45`]

## Architecture Patterns

### System Architecture Diagram

```text
BLE button notification ─┐
                         ├─> serialized PlaylistTransport ─> MediaPlayer
Flutter method request ──┤              │                       │
                         │              ├─> native snapshot ─────┴─> Flutter UI
Android media command ───┘              └─> MediaSession ─> MediaStyle notification / lock screen

ReadinessService foreground lifetime ─> BLE GATT readiness (kept active when media UI is hidden)
```

The arrows represent commands flowing into one native transport and resulting state flowing out. The native service remains the lifecycle boundary for BLE; publishing or hiding the media session does not stop or dispose that service. The media notification is an output surface synchronized from the same transport snapshot. [VERIFIED: `ReadinessService.kt:37-45,217-267,269-283,319-349`; `PlaylistTransport.kt:3-10,46-99`]

### Recommended Project Structure

Follow existing ownership; add a small Kotlin media-session adapter/state publisher alongside `ReadinessService`, keep transport state decisions in `PlaylistTransport`, extend `MainActivity` channel request/snapshot plumbing, and add Flutter UI/state mapping in `app/lib/main.dart`. Keep unit-testable transition logic in Kotlin rather than tying it to framework notification calls. [VERIFIED: `MainActivity.kt:23-45`; `ReadinessService.kt:37-45`; `PlaylistTransport.kt:5-10`; `03-CONTEXT.md` code context]

### Pattern 1: Publish confirmed state to Android media surfaces

**What:** In the native player's prepared/started/paused/next/stopped/completed callbacks, derive title, playback state, and supported transport actions from the transport snapshot. Update session metadata and state, then update the foreground notification. Android 13+ derives visible actions from `PlaybackState`; API 28 derives its older notification buttons from the MediaStyle action list. [CITED: [Android 13 media controls](https://developer.android.com/about/versions/13/behavior-changes-13), [mobile media surfaces](https://developer.android.com/media/implement/surfaces/mobile)]

**When to use:** Every app-, button-, and system-originated transition, including recoverable failures and natural completion.

**Example:**

```kotlin
// Source: https://developer.android.com/reference/android/media/session/MediaSession
session.setMetadata(
    MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, confirmedTitle)
        .build()
)
session.setPlaybackState(
    PlaybackState.Builder()
        .setActions(PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT)
        .setState(PlaybackState.STATE_PLAYING, positionMs, 1f)
        .build()
)
session.isActive = true
```

Set `ACTION_PLAY` when the session reports paused/stopped and `ACTION_PAUSE` when it reports playing; expose `ACTION_SKIP_TO_NEXT` in both states if Next is available. Attach the session token to the `MediaStyle` notification. In Android 13+ this action set is used to build the system media controls. [CITED: [Android 13 media controls](https://developer.android.com/about/versions/13/behavior-changes-13), [MediaStyle API](https://developer.android.com/reference/android/app/Notification.MediaStyle)]

### Pattern 2: Keep media visibility independent from BLE foreground readiness

**What:** On API 29+, start the service as `connectedDevice` before scanning, as it does now. On confirmed playback, call `startForeground` again with `connectedDevice | mediaPlayback` and a MediaStyle notification. On pause, Stop, final-track completion, or player error, set the session inactive, clear or replace its active media presentation with the generic readiness notification, and call `startForeground` with the still-required `connectedDevice` type. For API 28, keep the existing untyped two-argument startup path because the typed overload is API 29+. [VERIFIED: `ReadinessService.kt:129-164,290-295`; CITED: [Android FGS type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required), [ServiceInfo API](https://developer.android.com/reference/android/content/pm/ServiceInfo)]

**Why this boundary matters:** Android 14 checks the manifest service type, the type permission, and runtime prerequisites. The manifest's exact declarations include `android.permission.FOREGROUND_SERVICE`, `android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE`, `android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK`, and `android:foregroundServiceType="connectedDevice|mediaPlayback"`. Current permission flow grants BLE scan/connect before the service starts; keep that path intact. [VERIFIED: `AndroidManifest.xml:7-10,37-40`; `MainActivity.kt:66-110`; CITED: [Android FGS type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required)]

**Visibility inference:** `MediaSession.setActive(false)` makes the session undiscoverable to system controllers, and replacing the media-style foreground notification with the current readiness-only notification removes the active media affordance while retaining the required BLE notification. This is an implementation recommendation inferred from Android's session/notification APIs; prove the behavior on both API 28 Samsung lock screen and a physical Android 13+ device. [CITED: [MediaSession API](https://developer.android.com/reference/android/media/session/MediaSession), [MediaStyle API](https://developer.android.com/reference/android/app/Notification.MediaStyle); ASSUMED: exact system UI hiding behavior across device/OEM versions]

The current service's exact typed promotion calls are `android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE` before BLE work and `android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK` during playback. Keep this progression and add the inverse media-type removal transition when playback becomes inactive. [VERIFIED: `ReadinessService.kt:158-164,290-295`]

### Pattern 3: Serialize transitions and make retries explicit

**What:** Route Flutter requests, media-session callbacks, BLE notifications, and player callbacks through the service's main-looper transition owner. Use the existing generation/token invalidation model to ignore callbacks from replaced players. Return a native acknowledgement/snapshot for commands; Flutter must not set playing/selected state optimistically. [VERIFIED: `ReadinessService.kt:38,217-267,269-283,297-302`; `PlaylistTransport.kt:3-10,45-46,102-173`; `main.dart:50-95`]

**Actionable transition rules:**

1. Selecting while paused/stopped sets the selected index and prepares from the beginning with `wantsPlayback=false`; only a later Play starts it. Selecting/Next while playing retains `wantsPlayback=true`, prepares the new track, then starts it after native preparation succeeds. These are locked Phase 3 decisions. [VERIFIED: `03-CONTEXT.md` D-01–D-03; `PlaylistTransport.kt:66-89,119-150`]
2. On recoverable prepare failure, preserve selected index and native error detail, release/reset the broken player to a retryable state, and keep Play available to create a fresh player from the selected track's beginning. The current failure callback reports an error but does not itself complete this retry transition; implement and test it explicitly. [VERIFIED: `ReadinessService.kt:65-69,285-288`; `PlaylistTransport.kt:119-169`; `03-UI-SPEC.md` UI Considerations]
3. If the service has already been disposed or is not accepting media commands, return an explicit rejected/unavailable result so Flutter shows the approved “Close and reopen Xmas Button.” fallback. Do not conflate this with BLE Retry setup. [VERIFIED: `03-UI-SPEC.md` Copywriting Contract and UI Considerations; `ReadinessService.kt:319-332`; `MainActivity.kt:25-37`]
4. For Pause, Stop, and last-track completion, publish inactive media state and restore a readiness-only foreground notification without disposing the BLE GATT session or stopping the service. For last-track completion, retain the established reset/cue-first transport behavior. [VERIFIED: `03-CONTEXT.md` D-03, D-07; `PlaylistTransport.kt:135-150`; `ReadinessService.kt:319-332`]
5. Keep readiness and player error state separate in the Flutter snapshot: BLE may still be Ready while one track is in a retryable error. Include selected track index/title, preparation state, playback state, and player detail from native; preserve readiness state when only player state changes. [VERIFIED: `03-UI-SPEC.md` UI Considerations; `ReadinessService.kt:352-355`; `MainActivity.kt:38-45`]

### Anti-Patterns to Avoid

- **Create a separate foreground BLE service for media or add a second audio owner:** splits lifecycle/state and makes Stop, button actions, and system controls capable of disagreeing. Keep one native service/transport. [VERIFIED: `03-CONTEXT.md` code context; `ReadinessService.kt:37-45`]
- **Publish “playing” or the new title before native confirmation:** a prepare/start error would make the Flutter list, notification, and player diverge. [VERIFIED: `03-UI-SPEC.md` Design Contract; `ReadinessService.kt:65-78,89-109`]
- **Stop the whole readiness service to hide a media control:** this tears down GATT and breaks the locked short press; replace the media notification/session presentation while keeping BLE foreground. [VERIFIED: `ReadinessService.kt:319-349`; `03-CONTEXT.md` D-07]
- **Expose Stop or unsupported actions in the media session:** session action bits and API 28 notification actions should expose only Play/Pause and Next. [VERIFIED: `03-CONTEXT.md` D-08]
- **Ignore audio focus:** continuing music after permanent focus loss or failing to duck/pause on transient loss conflicts with Android audio guidance. [CITED: [Manage audio focus](https://developer.android.com/media/optimize/audio-focus)]
- **Add an exported media receiver solely to keep BLE alive:** the current service has no external intent filter and is non-exported; active-session controls reach the registered `MediaSession` callback. A receiver for playback resumption is a separate, deferred capability. [VERIFIED: `AndroidManifest.xml:37-40`; CITED: [Android service element](https://developer.android.com/guide/topics/manifest/service-element), [MediaSession API](https://developer.android.com/reference/android/media/session/MediaSession)]

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Android lock-screen/notification media integration | A custom Flutter-rendered notification or a second notification action router | Android `MediaSession`, `PlaybackState`, `MediaMetadata`, and `MediaStyle` | System UI consumes standard session metadata/actions and differs between API 28 and API 33+. |
| Bluetooth background lifetime | A second service or a wakeful loop used only to preserve BLE | Existing `connectedDevice` foreground service and GATT session | It already owns connection lifetime; media-active state should only add/remove the playback FGS type and presentation. |
| Playback command sequencing | Flutter-only playlist state or direct player calls from each event source | Existing `PlaylistTransport` transition owner | It already serializes app/native transitions and invalidates obsolete asynchronous player callbacks. |

**Key insight:** The native transport snapshot should be the sole state source for Flutter and Android media controls. The UI and notification are projections of that state; neither should maintain its own truth about which song is cued or audible. [VERIFIED: `PlaylistTransport.kt:3-10,40-46`; `MainActivity.kt:38-45`]

## Common Pitfalls

### Pitfall 1: API 28 and API 33 use different control construction

**What goes wrong:** API 28 can show missing/wrong buttons if notification actions or compact-view slots are wrong; Android 13+ can ignore those choices and derive actions from playback state instead.
**Why it happens:** Android 13 changed system media controls to map `PlaybackState` state/actions to slots; pre-33 surfaces use notification action order.
**How to avoid:** Publish standard play/pause and next actions in `PlaybackState`, and build the API 28 MediaStyle notification with the same supported actions.
**Warning signs:** Newer controls show only Play/Pause, omit Next, or retain a stale title after a button action. [CITED: [Android 13 media controls](https://developer.android.com/about/versions/13/behavior-changes-13); VERIFIED: API 28 acceptance phone in `docs/phase-02-physical-evidence.md:10-15`]

### Pitfall 2: Deactivating media accidentally tears down BLE

**What goes wrong:** Stop/pause hides the notification by stopping the only service, so the connected button cannot start the next song while the screen is locked.
**Why it happens:** The same service currently owns BLE and MediaPlayer, while the Android media surface has its own active/inactive lifetime.
**How to avoid:** Keep the FGS running as `connectedDevice`; remove the media session from discovery and restore the readiness notification when playback is inactive.
**Warning signs:** Setup returns to Inactive, BLE connection drops, or a locked short press stops working after Pause/Stop. [VERIFIED: `ReadinessService.kt:319-349`; `03-CONTEXT.md` D-07]

### Pitfall 3: API 34 foreground-service promotion fails at runtime

**What goes wrong:** On API 34+, calling `startForeground` with an undeclared type, missing type permission, or no qualifying runtime permission throws rather than merely logging a warning.
**Why it happens:** Targeting API 34+ requires the manifest service type plus type-specific permission and runtime prerequisites. `connectedDevice` needs qualifying Bluetooth/runtime or listed permissions; mediaPlayback has no runtime prerequisite.
**How to avoid:** Preserve the current BLE permission-before-service sequence; promote with `connectedDevice` first, and add `mediaPlayback` only once actual playback starts. Keep manifest declarations aligned with the runtime bitmask.
**Warning signs:** `MissingForegroundServiceTypeException`, `SecurityException`, or failure before scan/playback. [CITED: [Android FGS type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required), [FGS types](https://developer.android.com/develop/background-work/services/fgs/service-types); VERIFIED: `AndroidManifest.xml:2-10,37-40`; `ReadinessService.kt:158-164,290-295`]

### Pitfall 4: Notification permission is mistaken for media-session visibility

**What goes wrong:** Treating a denied Android 13+ `POST_NOTIFICATIONS` grant as a reason to disable playback, or assuming the ordinary readiness FGS notice will be visible in the drawer.
**Why it happens:** FGS notices and media-session notifications have different permission display behavior. Media session notifications are exempt; denied ordinary FGS notices are hidden from the notification drawer but remain visible in Task Manager.
**How to avoid:** Do not add a notification permission gate to local playback solely for the media session. Verify media surface visibility separately from BLE FGS notice visibility.
**Warning signs:** Media controls appear but no generic readiness notification, or testing confuses Task Manager with the notification drawer. [CITED: [Android notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission), [Android 13 behavior changes](https://developer.android.com/about/versions/13/behavior-changes-13)]

### Pitfall 5: Focus or preparation failures leave stale UI

**What goes wrong:** Flutter claims Playing while the player is still preparing/failed, system media surfaces retain the previous title, or an old `MediaPlayer` callback starts audio after the user selected a different track.
**Why it happens:** UI commands can race asynchronous prepare and completion callbacks; Android media callbacks and BLE notifications are additional transition sources.
**How to avoid:** Keep all sources serialized through `PlaylistTransport`; keep using generation invalidation; publish title/state only from current-player callbacks; clear active media state on failure; implement Play retry from the preserved selected item. Handle focus loss as a native player transition and publish the resulting state.
**Warning signs:** Old title reappears after Next/selection, app and notification disagree, or retry uses a released player. [VERIFIED: `PlaylistTransport.kt:102-173`; `03-UI-SPEC.md` loading/error states; CITED: [Manage audio focus](https://developer.android.com/media/optimize/audio-focus)]

## Code Examples

Verified patterns from official sources:

### Build actions from playback state

```kotlin
// Source: https://developer.android.com/about/versions/13/behavior-changes-13
val action = if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
val state = PlaybackState.Builder()
    .setActions(action or PlaybackState.ACTION_SKIP_TO_NEXT)
    .setState(
        if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
        positionMs,
        1f,
    )
    .build()
session.setPlaybackState(state)
```

For API 28, attach `session.sessionToken` to framework `android.app.Notification.MediaStyle` and add notification actions in the order required by the compact layout. For API 33+, ensure the state and actions are complete because the system uses them to choose displayed controls. [CITED: [MediaStyle API](https://developer.android.com/reference/android/app/Notification.MediaStyle), [Android 13 media controls](https://developer.android.com/about/versions/13/behavior-changes-13)]

### Request audio focus around playback

```kotlin
// Source: https://developer.android.com/media/optimize/audio-focus
val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
    .setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    )
    .setOnAudioFocusChangeListener(focusListener)
    .build()

if (audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
    player.start()
}
```

Use the same `AudioFocusRequest` when abandoning focus. Pause or duck on focus loss and abandon focus at Stop/final completion. Android's current audio guidance calls for the request immediately before starting playback. [CITED: [Manage audio focus](https://developer.android.com/media/optimize/audio-focus)]

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| MediaStyle notification action order controls all Android media buttons | API 33+ system controls are derived from playback state and action bits; pre-33 still uses notification actions | Android 13 / API 33 | Keep both representations aligned; verify the Samsung API 28 notification separately from newer Quick Settings/lock-screen controls. |
| One foreground-service type selected only in manifest | API 34 target apps declare the service types and type permissions, then pass applicable runtime type bits; services can add types as work changes | Android 14 / API 34 | Keep connected-device promotion before BLE; add media playback while playing. |
| Notification permission denial hides all app notifications equally | Media-session notifications are exempt from Android 13's notification-permission display change; ordinary FGS drawer notices are affected | Android 13 / API 33 | Keep media control visibility acceptance separate from readiness FGS notification visibility. |

**Deprecated/outdated:** Do not plan around API 28 lock-screen legacy-only media behavior. The minimum supported phone uses a MediaStyle notification, and newer Android uses session state/action-based controls. [CITED: [legacy media session guidance](https://developer.android.com/media/legacy/mediasession), [Android 13 behavior changes](https://developer.android.com/about/versions/13/behavior-changes-13)]

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Setting the session inactive and replacing its MediaStyle FGS notification with a readiness notification hides the media player while the service stays active on API 28 and newer devices. | Pattern 2 | OEM/System UI may retain or display controls differently; D-07 requires direct device verification and an alternate notification update if needed. |

## Platform acceptance approach

Use a framework MediaSession and framework MediaStyle. The Samsung Android 9/API 28 notification uses explicit compact Pause and Next actions. Android 13 and newer derive system actions from PlaybackState. Both paths use the same serialized native transport and replace the playback notification with the readiness notification when playback becomes inactive.

Install the same inspected arm64 APK on the Samsung and a compatible API 33+ device. Verify the notification and lock screen separately, including the current title, system actions, title changes from app and button input, and visibility after Pause, Stop, and final completion. Verify locked BLE input after hiding the player. Pause resumes the same track and position. Stop and final completion cue the first track.

Actual OEM rendering requires device observation. An emulator can supplement system UI checks where compatible. Without real BLE evidence, record the affected cases as NOT RUN and keep platform acceptance pending.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Flutter | App and widget tests/build | ✓ | 3.50.1 / Dart 3.14.0 | — |
| JDK | Android Gradle build and Kotlin unit tests | ✓ | OpenJDK 17.0.21 | — |
| Android SDK | Compile/build | ✓ | Platforms 35, 36, 37.0 installed | — |
| Android adb device | API 28 acceptance | ✓ | Samsung SM-G955W, API 28 attached by USB | — |
| Android 13+ device or emulator | Newer notification/media-surface acceptance | ✗ | No API 33+ device; `emulator` executable and system images absent | Obtain a physical Android 13+ device before final BG-02 acceptance |

Local checks were read-only; no tests or device operations were run. The saved physical acceptance record identifies its phone as `Samsung SM-G955W, Android 9 / API 28`. [VERIFIED: local command outputs on 2026-12-01; `docs/phase-02-physical-evidence.md:10-15`]

## Validation Architecture

Skipped because `.planning/config.json` explicitly contains `"nyquist_validation": false` in the workflow object. The existing CI nevertheless runs Flutter tests, native Android JVM unit tests, and an Android arm64 release build. [VERIFIED: `.planning/config.json` workflow setting; `.github/workflows/build-artifacts.yml:75-99`]

### Existing CI checks

| Purpose | Exact command | Evidence |
|---------|---------------|----------|
| Flutter tests | `flutter test --concurrency=1` | `.github/workflows/build-artifacts.yml:89-91` |
| Release APK build | `flutter build apk --release --target-platform android-arm64 --build-number "$GITHUB_RUN_NUMBER"` | `.github/workflows/build-artifacts.yml:93-95` |
| Native Kotlin/JVM tests | `./gradlew --no-daemon --max-workers=1 :app:testDebugUnitTest` | `.github/workflows/build-artifacts.yml:97-99` |

For this phase, extend the pure Kotlin JVM suite to cover media-state/action mapping and ordered transitions: paused/stopped inactive; playing active with correct title; app selection while playing resumes from the chosen track beginning; system Play/Pause and Next route through the same transport; failure preserves selection and permits fresh prepare; Stop/final completion hide media state without disposing BLE readiness. Extend Flutter widget tests for native snapshot rendering, selected semantics, disabled preparation, retryable track error, and native rejection fallback. Keep physical media-surface acceptance as a manual device gate: JVM/widget tests cannot establish System UI or OEM lock-screen rendering. [VERIFIED: `03-CONTEXT.md` existing tests; `PlaylistTransportTest.kt:9-16,36-75,130-149,200-223`; `03-UI-SPEC.md` acceptance states]

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | No | No user/account authentication or remote identity exists in the offline demo. |
| V3 Session Management | Yes, native media-session lifecycle only | Keep one session per playback owner; deactivate on pause/Stop/end and release it when the service is destroyed. Do not confuse this with an authenticated-user session. |
| V4 Access Control | Yes | Preserve `ReadinessService` as non-exported; keep the launcher activity as the only externally launchable app component; avoid external receivers unless a separately required use case is added. |
| V5 Input Validation | Yes | Validate channel method name/arguments and selected playlist index; reject unknown commands without mutating transport. |
| V6 Cryptography | No | No secrets, remote data, or cryptographic protocol are introduced by native media controls. |

### Known Threat Patterns for Flutter + Android native service

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Exporting the readiness service or a media receiver | Elevation of privilege | Keep internal service `android:exported="false"`; make launcher activity exported only for its launch intent. Android recommends explicitly declaring exported behavior. |
| Forged app channel arguments or invalid track indexes | Tampering | Validate argument types and range at the Kotlin bridge before dispatch; keep `PlaylistTransport` as the state validator/owner. |
| Stale player callbacks changing current playback after a newer selection | Tampering / denial of service | Preserve generation tokens and ignore callbacks from retired player instances. |

The current manifest uses explicit export values: `android:exported="true"` for the launcher activity and `android:exported="false"` for the readiness service. Android's service guidance says false restricts invocation to the same app/user ID; do not widen that boundary to make media controls work. [VERIFIED: `AndroidManifest.xml:15-40`; CITED: [Android exported components](https://developer.android.com/privacy-and-security/risks/android-exported), [service element](https://developer.android.com/guide/topics/manifest/service-element)]

## Sources

### Primary (HIGH confidence)

- [Android `MediaSession` API](https://developer.android.com/reference/android/media/session/MediaSession) — active/inactive state, callback, playback state, metadata, and lifecycle.
- [Android `Notification.MediaStyle` API](https://developer.android.com/reference/android/app/Notification.MediaStyle) — session token association for media notifications.
- [Android 13 behavior changes](https://developer.android.com/about/versions/13/behavior-changes-13) and [mobile media surfaces](https://developer.android.com/media/implement/surfaces/mobile) — API 33+ controls derived from PlaybackState and pre-33 action behavior.
- [Android 14 foreground-service type requirements](https://developer.android.com/about/versions/14/changes/fgs-types-required) and [FGS service types](https://developer.android.com/develop/background-work/services/fgs/service-types) — connectedDevice/mediaPlayback declarations, runtime promotion, and permissions.
- [Android notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission) — media-session notification exemption and FGS notification behavior.
- [Android audio focus guidance](https://developer.android.com/media/optimize/audio-focus) — request timing, interruption handling, and API-level differences.
- [Android exported-component security](https://developer.android.com/privacy-and-security/risks/android-exported) and [service element](https://developer.android.com/guide/topics/manifest/service-element) — component visibility and FGS manifest metadata.
- [Legacy media session guidance](https://developer.android.com/media/legacy/mediasession) — system lock-screen/media notification behavior and media metadata/state expectations.

### Secondary (MEDIUM confidence)

- Local source-of-truth files opened during this research: `.planning/phases/03-visible-media-experience/03-CONTEXT.md`, `03-UI-SPEC.md`, `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`, `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt`, `MainActivity.kt`, `PlaylistTransport.kt`, `app/android/app/src/main/AndroidManifest.xml`, `app/lib/main.dart`, `.github/workflows/build-artifacts.yml`, `docs/phase-02-physical-evidence.md`, `.planning/config.json`.
- Local tooling/device observations on 2026-12-01: Flutter/Dart versions, JDK 17, Android SDK platforms, attached API 28 Samsung device, and absent emulator executable/system images.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — fits the locked native Kotlin ownership, current code, and official framework APIs.
- Architecture: MEDIUM — ownership and FGS requirements are documented; visibility changes need device acceptance.
- Pitfalls: HIGH — source-grounded in Android API behavior and the current transport/service lifecycle.

**Research date:** 2026-12-01
**Valid until:** 2027-01-01
