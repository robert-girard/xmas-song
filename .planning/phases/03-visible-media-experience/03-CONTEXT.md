# Phase 3 — Visible Media Experience

**Gathered** 2026-12-01

**Status** Ready for planning

<domain>

## Phase boundary

Show the button connection and complete bundled song list in the Android app. Let users change the current playlist position and use Android media controls during playback. Keep the ordered offline playlist and the Phase 2 transport behavior.

</domain>

<decisions>

## Implementation decisions

### Song selection

- **D-01:** Tapping a song while paused or stopped cues the beginning of that song and waits for Play. Play from the app or a short press on the connected button starts the cued song.
- **D-02:** Apply the same playback-state preservation as Phase 2 Next when a song is selected during playback. Switch to the selected song from the beginning and continue playing. This carries forward the existing transport behavior.
- **D-03:** Keep the bundled order. Stop and natural completion of the last song return the playlist to the beginning for the next Play.

### App layout

- **D-04:** Show button connection status above the complete song list. Highlight the current or cued song in the list, including when paused or stopped. Use a visual treatment that distinguishes the selection and an accessible selected state.
- **D-05:** Provide Stop in the app. It performs the same Stop and reset as the physical long press. Provide a way to play a cued song from the app.

### Android media controls

- **D-06:** During playback, show the current song and standard transport controls in Android's media notification and lock screen. Keep metadata and controls synchronized with playback changes from the app and the physical button.
- **D-07:** Hide the Android media player when paused. Treat Stop and natural end of the playlist as inactive playback as well. Keep BLE readiness independent of media control visibility so a short press still works when locked.
- **D-08:** Plan for Play/Pause and Next on Android's media surfaces. Stop is provided in the app and by the physical button. The planner should verify what the Android 9 demo device exposes and how newer Android versions display the controls.

</decisions>

<canonical_refs>

## Canonical references

- `.planning/ROADMAP.md` defines the Phase 3 scope and acceptance criteria.
- `.planning/REQUIREMENTS.md` defines BG-02 and UI-01 and records completed playback requirements.
- `.planning/PROJECT.md` records the offline demo scope and project constraints.
- `.planning/phases/02-complete-three-command-control/02-CONTEXT.md` defines ordered playback, Stop reset, and Next behavior.
- `PRD.md` §6.2 includes the original Android media and UI requirements.
- `PROTOCOL.md` defines the three physical button commands.
- `docs/phase-02-physical-evidence.md` identifies the Samsung Android 9 / API 28 acceptance device and records physical playback checks.
- `app/assets/AUDIO-LICENSES.md` identifies the bundled recordings and distribution rights.

</canonical_refs>

<code_context>

## Existing code

- `app/lib/main.dart` shows the setup and readiness view. It receives current state through the platform channel.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt` bridges Flutter requests and native state updates.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` owns BLE, MediaPlayer, the bundled track resources, and the existing readiness notification.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransport.kt` owns playlist position, playback intent, and Stop reset. Reuse this authority for the app and Android controls so their state agrees with the button.
- `app/test/readiness_status_test.dart` and `app/android/app/src/test/kotlin/org/xmasbutton/phase01/xmas_button/PlaylistTransportTest.kt` provide Flutter and Kotlin test starting points. `.github/workflows/build-artifacts.yml` runs both suites on PRs to main.

</code_context>

<specifics>

## Acceptance example

With playback stopped, tap Deck the Halls. The playlist highlights Deck the Halls and remains silent until Play. While it plays, Android shows that title in its media controls. Pause hides those controls. Stop in the app cues Jingle Bells, and the next short press plays it from the beginning.

</specifics>

<deferred>

## Deferred work

Automatic BLE recovery remains in Phase 4.

</deferred>
